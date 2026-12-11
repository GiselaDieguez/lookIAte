package ar.edu.uai.lia.lookiate.repository;

import ar.edu.uai.lia.lookiate.audit.BitacoraFilter;
import ar.edu.uai.lia.lookiate.model.BitacoraEntry;
import org.springframework.data.domain.Page;

public interface BitacoraRepository extends Repository<BitacoraEntry, String> {

    /** Búsqueda combinada, de lo más nuevo a lo más viejo. */
    Page<BitacoraEntry> search(BitacoraFilter filter, int page, int size);
}
