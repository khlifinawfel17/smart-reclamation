package tn.pfa.smart_reclamation.service;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import tn.pfa.smart_reclamation.dto.StatisticsReport;

@Service
public class ReportService {
    public enum Type { RECLAMATIONS, EMPLOYES, IA }
    public record Section(String name, List<String> headers, List<List<?>> rows) {
        Section(String name,String... headers) { this(name,List.of(headers),new ArrayList<>()); }
        void add(Object... values) { rows.add(Arrays.asList(values)); }
    }
    public record Report(String title, LocalDate from, LocalDate to, LocalDateTime generated,
                         String filters, String observation, List<Section> sections) {}

    private Section distribution(String name, Map<String,Long> counts) {
        var section=new Section(name,"Groupe","Nombre");
        counts.forEach(section::add);
        return section;
    }

    public Report build(Type type,StatisticsReport s,String filters) {
        var summary=new Section("Synthèse","Indicateur","Valeur");
        var sections=new ArrayList<Section>();
        sections.add(summary);
        String title,observation;
        switch(type) {
            case RECLAMATIONS -> {
                title="Réclamations";
                var o=s.overview();
                summary.add("Total créé sur la période",o.get("total"));
                summary.add("Résolues",o.get("resolved"));
                summary.add("Clôturées",o.get("closed"));
                summary.add("Actives",o.get("active"));
                summary.add("Non affectées",o.get("unassigned"));
                summary.add("Taux de résolution",o.get("resolutionRate") instanceof Number n?n.doubleValue()/100:null);
                summary.add("Résolution moyenne (s)",o.get("meanSeconds"));
                summary.add("Résolution médiane (s)",o.get("medianSeconds"));
                observation=o.get("over7")+" dossiers créés sur la période sont encore actifs après 7 jours.";
                sections.add(distribution("Catégories",s.categories()));
                sections.add(distribution("Statuts",s.statuses()));
                sections.add(distribution("Priorités",s.priorities()));
                var events=new Section("Réclamations","Début du bloc","Créations","Résolutions","Clôtures");
                s.trends().forEach(t->events.add(t.date(),t.created(),t.resolved(),t.closed()));
                sections.add(events);
            }
            case EMPLOYES -> {
                title="Suivi des employés";
                if(s.employees().size()>1000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Filtrez par employé.");
                var team=new Section("Employés","Matricule","Affectées","Actives","Résolutions","Moyenne (s)");
                sections.add(team);
                long enabled=0,assigned=0,active=0,resolved=0;
                for(var row:s.employees()) {
                    enabled+=((Number)row.get("enabledCount")).longValue();
                    assigned+=((Number)row.get("assigned")).longValue();
                    active+=((Number)row.get("active")).longValue();
                    resolved+=((Number)row.get("resolved")).longValue();
                    team.add("EMP-"+row.get("id"),row.get("assigned"),row.get("active"),row.get("resolved"),row.get("meanSeconds"));
                }
                summary.add("Comptes employés actifs",enabled);
                summary.add("Affectations actuelles",assigned);
                summary.add("Charge active actuelle",active);
                summary.add("Résolutions sur la période",resolved);
                observation=active+" dossiers actifs affectés. La charge actuelle ne mesure pas la qualité du travail.";
            }
            case IA -> {
                title="Intelligence artificielle";
                var a=s.ai();
                var t=a.totals();
                summary.add("Analyses demandées",t.get("total"));
                summary.add("Terminées",t.get("completed"));
                summary.add("Échecs",t.get("failed"));
                summary.add("Temps moyen (ms)",t.get("meanMs"));
                summary.add("Suggestions acceptées",t.get("accepted"));
                summary.add("Avis utiles",t.get("positive"));
                summary.add("Avis négatifs",t.get("negative"));
                for(String key:List.of("LLM","RULE_BASED"))
                    summary.add(key.equals("LLM")?"Ollama":"Secours par règles",a.providers().stream()
                        .filter(p->key.equals(p.get("provider"))).map(p->p.get("volume")).findFirst().orElse(0));
                sections.add(distribution("Sentiments",a.sentiments()));
                sections.add(distribution("Intelligence artificielle",a.priorities()));
                observation=t.get("claims")+" dossiers distincts. Les priorités suggérées et sentiments ne mesurent pas la précision.";
            }
            default -> throw new IllegalArgumentException();
        }
        return new Report(title,s.from(),s.to(),s.observedAt(),filters,observation,sections);
    }
}