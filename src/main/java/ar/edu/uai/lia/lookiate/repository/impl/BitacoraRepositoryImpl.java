package ar.edu.uai.lia.lookiate.repository.impl;

import ar.edu.uai.lia.lookiate.audit.Activity;
import ar.edu.uai.lia.lookiate.audit.BitacoraFilter;
import ar.edu.uai.lia.lookiate.model.BitacoraEntry;
import ar.edu.uai.lia.lookiate.repository.BitacoraRepository;
import ar.edu.uai.lia.lookiate.repository.jpa.BitacoraJpaRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Repository
public class BitacoraRepositoryImpl implements BitacoraRepository {
    private final BitacoraJpaRepository repository;

    public BitacoraRepositoryImpl(BitacoraJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public BitacoraEntry save(BitacoraEntry entity) {
        return repository.save(entity);
    }

    @Override
    public Optional<BitacoraEntry> findById(String id) {
        return repository.findById(id);
    }

    @Override
    public List<BitacoraEntry> findAll() {
        return repository.findAll();
    }

    @Override
    public void delete(String id) {
        repository.deleteById(id);
    }

    @Override
    public Page<BitacoraEntry> search(BitacoraFilter f, int page, int size) {
        return repository.findAll(toSpecification(f),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "occurredAt")));
    }

    private static Specification<BitacoraEntry> toSpecification(BitacoraFilter f) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (notBlank(f.user())) {
                where.add(cb.like(cb.lower(root.get("userEmail")), like(f.user())));
            }
            if (f.activity() != null) {
                where.add(cb.equal(root.get("activity"), f.activity()));
            }
            if (f.module() != null) {
                where.add(cb.equal(root.get("module"), f.module()));
            }
            if (f.criticality() != null) {
                where.add(cb.equal(root.get("criticality"), f.criticality()));
            }
            if (f.from() != null) {
                where.add(cb.greaterThanOrEqualTo(root.get("occurredAt"), f.from()));
            }
            if (f.to() != null) {
                where.add(cb.lessThan(root.get("occurredAt"), f.to()));
            }
            if (notBlank(f.text())) {
                // El texto busca en el detalle y en la descripción de la actividad.
                String needle = f.text().trim().toLowerCase(Locale.ROOT);
                List<Activity> byDescription = Arrays.stream(Activity.values())
                        .filter(a -> a.getDescription().toLowerCase(Locale.ROOT).contains(needle))
                        .toList();
                Predicate inDetail = cb.like(cb.lower(root.get("detail")), like(needle));
                where.add(byDescription.isEmpty() ? inDetail
                        : cb.or(inDetail, root.get("activity").in(byDescription)));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    private static String like(String s) {
        String escaped = s.trim().toLowerCase(Locale.ROOT).replace("%", "").replace("_", "");
        return "%" + escaped + "%";
    }
}
