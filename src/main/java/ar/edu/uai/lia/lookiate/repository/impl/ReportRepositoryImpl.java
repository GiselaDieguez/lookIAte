package ar.edu.uai.lia.lookiate.repository.impl;

import ar.edu.uai.lia.lookiate.audit.Activity;
import ar.edu.uai.lia.lookiate.repository.ReportRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
@Transactional(readOnly = true)
public class ReportRepositoryImpl implements ReportRepository {

    private final EntityManager em;

    public ReportRepositoryImpl(EntityManager em) {
        this.em = em;
    }

    @Override
    public List<ActivityEvent> activityBetween(Instant from, Instant to) {
        return em.createQuery("""
                        select new ar.edu.uai.lia.lookiate.repository.ReportRepository$ActivityEvent(e.occurredAt, e.activity)
                        from BitacoraEntry e where e.occurredAt >= :from and e.occurredAt < :to""", ActivityEvent.class)
                .setParameter("from", from).setParameter("to", to)
                .getResultList();
    }

    @Override
    public Map<String, Long> garmentsByUser() {
        Map<String, Long> result = new HashMap<>();
        em.createQuery("select w.user.userId, count(g) from Garment g join g.wardrobe w group by w.user.userId",
                        Object[].class)
                .getResultList()
                .forEach(r -> result.put((String) r[0], ((Number) r[1]).longValue()));
        return result;
    }

    @Override
    public Map<String, OutfitTotals> outfitsByUser() {
        Map<String, OutfitTotals> result = new HashMap<>();
        em.createQuery("""
                        select o.userId, count(o),
                               sum(case when o.visibility = true then 1 else 0 end),
                               sum(coalesce(o.likesCount, 0))
                        from Outfit o where o.userId is not null group by o.userId""", Object[].class)
                .getResultList()
                .forEach(r -> result.put((String) r[0], new OutfitTotals(number(r[1]), number(r[2]), number(r[3]))));
        return result;
    }

    @Override
    public Map<String, Instant> lastActivityByUser(Activity activity) {
        Map<String, Instant> result = new HashMap<>();
        em.createQuery("""
                        select e.userId, max(e.occurredAt) from BitacoraEntry e
                        where e.activity = :activity and e.userId is not null group by e.userId""", Object[].class)
                .setParameter("activity", activity)
                .getResultList()
                .forEach(r -> result.put((String) r[0], (Instant) r[1]));
        return result;
    }

    private static long number(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
    }
}
