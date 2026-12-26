# Smart Réclamation

Projet de fin d’année en informatique et multimédia à l’ISIMS. Cette application web organise le traitement des réclamations, du dépôt par le client jusqu’au suivi par les équipes. Il s’agit d’un projet universitaire indépendant.

## Fonctionnalités

- Le client dépose une réclamation et suit son état.
- L’administrateur répartit les dossiers entre les employés et consulte les statistiques.
- L’employé consulte ses dossiers, ajoute des notes internes et met à jour le statut.
- Une aide à l’analyse repose sur des règles et peut utiliser un modèle local via Ollama.

## Technologies

Java 21, Spring Boot, Spring Security, JWT, Spring Data JPA, MySQL 8, HTML, CSS et JavaScript.

## Démarrage local

1. Installer le JDK 21 et MySQL 8. Créer une base vide nommée smartrec avec le jeu de caractères utf8mb4.
2. Depuis la racine du projet, dans le client MySQL, sélectionner la nouvelle base avec `USE smartrec;` puis importer `SOURCE deploy/schema.sql;`. Ce schéma comprend déjà les migrations du dossier db. Ne pas les rejouer.
3. Créer un utilisateur MySQL dédié avec les droits SELECT, INSERT, UPDATE et DELETE sur cette base.
4. Définir les variables suivantes dans le terminal. Conserver les secrets en dehors du dépôt.

| Variable | Valeur |
| --- | --- |
| SPRING_PROFILES_ACTIVE | prod |
| SPRING_DATASOURCE_URL | jdbc:mysql://127.0.0.1:3306/smartrec |
| DB_USERNAME | Nom du compte MySQL dédié |
| DB_PASSWORD | Mot de passe de ce compte |
| JWT_SECRET | Clé aléatoire de 32 octets minimum encodée en Base64 |
| SERVER_ADDRESS | 127.0.0.1 |
| SERVER_PORT | 8081 |

5. Exécuter ./mvnw spring-boot:run sous Linux ou .\mvnw.cmd spring-boot:run sous Windows.
6. Ouvrir http://127.0.0.1:8081 dans le navigateur.

Les tests d’intégration nécessitent une base isolée reclamation_test et un compte de test dédié. Ils écrivent des données fictives.
