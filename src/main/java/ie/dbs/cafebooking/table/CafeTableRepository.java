package ie.dbs.cafebooking.table;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Spring Data JPA generates the SQL for these derived query methods
 * from the method names.
 */
public interface CafeTableRepository extends JpaRepository<CafeTable, Long> {

    List<CafeTable> findAllByOrderByTableNumberAsc();

    List<CafeTable> findByActiveTrueOrderByTableNumberAsc();

    /** Active tables big enough for the party, smallest suitable table first. */
    List<CafeTable> findByActiveTrueAndSeatsGreaterThanEqualOrderBySeatsAscTableNumberAsc(int partySize);

    boolean existsByTableNumber(Integer tableNumber);

    boolean existsByTableNumberAndIdNot(Integer tableNumber, Long id);

    long countByActiveTrue();
}
