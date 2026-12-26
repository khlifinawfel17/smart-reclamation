import java.io.Console;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.util.Arrays;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** Offline bootstrap. Run once, while the web service is stopped. */
class FirstAdmin {
    public static void main(String[] args) throws Exception {
        Console console=System.console();
        if(console==null) throw new IllegalStateException("Terminal interactif requis");
        String url=System.getenv("SPRING_DATASOURCE_URL");
        String dbUser=System.getenv("DB_USERNAME");
        if(url==null || !url.startsWith("jdbc:mysql://") || dbUser==null)
            throw new IllegalArgumentException("Vérifier SPRING_DATASOURCE_URL et DB_USERNAME");
        String username=console.readLine("Identifiant administrateur : ").trim();
        String email=console.readLine("Adresse mail : ").trim();
        if(!username.matches("[A-Za-z0-9_]{5,40}") || email.length()>150 || !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))
            throw new IllegalArgumentException("Identifiant ou adresse invalide");
        char[] password=console.readPassword("Mot de passe unique (16 caractères minimum) : ");
        char[] confirm=console.readPassword("Confirmation : ");
        char[] db=console.readPassword("Mot de passe MySQL du compte de service : ");
        try {
            if(password.length<16 || StandardCharsets.UTF_8.encode(CharBuffer.wrap(password)).remaining()>72
                    || !Arrays.equals(password,confirm))throw new IllegalArgumentException("Mot de passe invalide");
            String hash=new BCryptPasswordEncoder(12).encode(CharBuffer.wrap(password));
            try(var connection=DriverManager.getConnection(url,dbUser,new String(db));
                var query=connection.createStatement()) {
                connection.setAutoCommit(false);
                try(var locked=query.executeQuery("SELECT GET_LOCK('smartrec_first_admin',5)")) {
                    if(!locked.next() || locked.getInt(1)!=1)throw new IllegalStateException("Verrou indisponible");
                }
                if(!connection.getCatalog().equals(console.readLine("Confirmez le nom de la base cible : ")))
                    throw new IllegalStateException("Base incorrecte");
                try(var existing=query.executeQuery("SELECT COUNT(*) FROM app_users WHERE role='ADMIN'")) {
                    if(!existing.next() || existing.getLong(1)!=0)throw new IllegalStateException("Un administrateur existe déjà");
                }
                try(var statement=connection.prepareStatement("""
                    INSERT INTO app_users(username,password,full_name,email,role,enabled,client_id)
                    VALUES (?,?,'Administration',?,'ADMIN',1,NULL)
                    """)) {
                    statement.setString(1,username);
                    statement.setString(2,hash);
                    statement.setString(3,email);
                    if(statement.executeUpdate()!=1)throw new IllegalStateException("Un administrateur existe déjà");
                    connection.commit();
                    console.printf("Premier administrateur créé.%n");
                }
            } catch(java.sql.SQLException failure) {
                throw new IllegalStateException("Échec MySQL. Vérifier connexion, droits, contraintes et doublons.");
            }
        } finally {
            Arrays.fill(password,'\0');
            Arrays.fill(confirm,'\0');
            Arrays.fill(db,'\0');
        }
    }
}