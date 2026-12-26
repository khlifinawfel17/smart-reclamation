package tn.pfa.smart_reclamation.controller;

import tn.pfa.smart_reclamation.dto.TunisianPhone;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import tn.pfa.smart_reclamation.entity.AppUser;
import tn.pfa.smart_reclamation.enums.Role;
import tn.pfa.smart_reclamation.exception.BusinessException;
import tn.pfa.smart_reclamation.exception.ResourceNotFoundException;
import tn.pfa.smart_reclamation.repository.AppUserRepository;
import tn.pfa.smart_reclamation.security.StaffAuthorizationService;

@RestController
@RequestMapping("/api/admin/employees")
@PreAuthorize("hasRole('ADMIN')")
@Transactional(isolation = Isolation.READ_COMMITTED)
public class AdminEmployeeController {
    private static final String DIRECTORY = """
        select u.id,u.username,u.full_name as fullName,u.email,u.enabled,
          p.first_name as firstName,p.last_name as lastName,p.phone,
          (select count(*) from reclamations r where r.assigned_employee_id=u.id
            and r.status in ('NEW','IN_PROGRESS','WAITING')) as workload,
          (select count(*) from reclamations r where r.assigned_employee_id=u.id) as total,
          (select count(*) from reclamations r where r.assigned_employee_id=u.id and r.status='RESOLVED') as resolved
        from app_users u left join employee_profiles p on p.user_id=u.id
        """;
    private static final String FILTER = """
         where u.role='EMPLOYEE' and (? is null or u.enabled=?)
           and (locate(?,u.full_name)>0 or locate(?,u.username)>0 or locate(?,u.email)>0)
        """;
    private static final Map<String,String> SORTS = Map.of("name","u.full_name","username","u.username",
            "email","u.email","workload","workload","id","u.id");
    private final JdbcTemplate db;
    private final AppUserRepository users;
    private final StaffAuthorizationService accounts;
    private final PasswordEncoder passwords;

    public AdminEmployeeController(JdbcTemplate db, AppUserRepository users, StaffAuthorizationService accounts,
                                   PasswordEncoder passwords) {
        this.db=db;
        this.users=users;
        this.accounts=accounts;
        this.passwords=passwords;
    }

    public record Profile(@NotBlank @Size(max=45) String firstName, @NotBlank @Size(max=45) String lastName,
            @NotBlank @Email @Size(max=150) String email,
            @Pattern(regexp=TunisianPhone.PATTERN, message=TunisianPhone.MESSAGE) String phone,
            @Null String role) {}

    public record Creation(@NotNull @Valid Profile profile,
            @NotBlank @Size(min=3,max=50) @Pattern(regexp="[A-Za-z0-9._-]+") String username,
            @NotBlank @Size(min=8,max=72) String password, @NotNull String confirmation, @Null String role) {
        @Override public String toString() { return "Creation[employé]"; }
    }

    public record State(@NotNull Boolean enabled, @Null String role) {}

    @GetMapping
    public Map<String,Object> list(@RequestParam(defaultValue="") @Size(max=150) String keyword,
            @RequestParam(required=false) Boolean enabled,
            @RequestParam(defaultValue="name") @Pattern(regexp="name|username|email|workload|id") String sort,
            @RequestParam(defaultValue="0") @Min(0) @Max(10000000) int page,
            @RequestParam(defaultValue="10") @Min(1) @Max(100) int size) {
        String term=keyword.trim();
        long count=db.queryForObject("select count(*) from app_users u "+FILTER,Long.class,enabled,enabled,term,term,term);
        var rows=db.queryForList(DIRECTORY+FILTER+" order by "+SORTS.get(sort)+",u.id limit ? offset ?",
                enabled,enabled,term,term,term,size,page*size);
        return Map.of("content",rows,"totalElements",count,"totalPages",(count+size-1)/size);
    }

    @GetMapping("/{id}")
    public Map<String,Object> detail(@PathVariable long id) {
        return db.queryForList(DIRECTORY+" where u.role='EMPLOYEE' and u.id=?",id).stream()
                .findFirst().orElseThrow(()->new ResourceNotFoundException("Employé",id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> create(@Valid @RequestBody Creation request, Principal principal) {
        if (!request.password().equals(request.confirmation()) || request.password().getBytes(StandardCharsets.UTF_8).length>72)
            throw new BusinessException("Vérifiez la confirmation et la limite de 72 octets du mot de passe.");
        if (users.existsByUsername(request.username()) || users.existsByEmail(request.profile().email()))
            throw new BusinessException("Identifiant ou adresse e-mail déjà utilisé.");
        var user=new AppUser();
        user.setRole(Role.EMPLOYEE);
        user.setUsername(request.username());
        user.setPassword(passwords.encode(request.password()));
        user.setEmail(request.profile().email());
        user.setFullName(fullName(request.profile()));
        long id=users.saveAndFlush(user).getId();
        saveProfile(id,request.profile());
        audit(principal,id,"CREATE");
        return detail(id);
    }

    @PatchMapping("/{id}")
    public Map<String,Object> edit(@PathVariable long id,@Valid @RequestBody Profile profile,Principal principal) {
        lock(id);
        if (db.queryForObject("select count(*) from app_users where email=? and id<>?",Long.class,profile.email(),id)>0)
            throw new BusinessException("Adresse e-mail déjà utilisée.");
        db.update("update app_users set full_name=?,email=? where id=?",fullName(profile),profile.email(),id);
        saveProfile(id,profile);
        audit(principal,id,"EDIT");
        return detail(id);
    }

    @PatchMapping("/{id}/enabled")
    public Map<String,Object> state(@PathVariable long id,@Valid @RequestBody State request,Principal principal) {
        lock(id);
        if (!request.enabled() && ((Number)detail(id).get("workload")).longValue()>0)
            throw new BusinessException("Réaffectez les dossiers actifs avant de désactiver cet employé.");
        db.update("update app_users set enabled=? where id=?",request.enabled(),id);
        audit(principal,id,request.enabled()?"ENABLE":"DISABLE");
        return detail(id);
    }

    private void lock(long id) {
        if (db.queryForList("select id from app_users where id=? and role='EMPLOYEE' for update",id).isEmpty())
            throw new ResourceNotFoundException("Employé",id);
    }

    private String fullName(Profile profile) {
        return profile.firstName().trim()+" "+profile.lastName().trim();
    }

    private void saveProfile(long id,Profile profile) {
        String phone=TunisianPhone.normalize(profile.phone());
        db.update("""
            insert into employee_profiles(user_id,first_name,last_name,phone) values(?,?,?,?)
            on duplicate key update first_name=?,last_name=?,phone=?
            """,id,profile.firstName().trim(),profile.lastName().trim(),phone,
                profile.firstName().trim(),profile.lastName().trim(),phone);
    }

    private void audit(Principal principal,long id,String operation) {
        var admin=accounts.requireAdmin(principal.getName());
        db.update("insert into employee_audit(employee_id,admin_id,operation) values(?,?,?)",id,admin.getId(),operation);
    }
}
