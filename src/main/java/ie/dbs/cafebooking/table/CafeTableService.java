package ie.dbs.cafebooking.table;

import ie.dbs.cafebooking.booking.BookingRepository;
import ie.dbs.cafebooking.common.BusinessRuleException;
import ie.dbs.cafebooking.common.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CafeTableService {

    private static final Logger log = LoggerFactory.getLogger(CafeTableService.class);

    private final CafeTableRepository tableRepository;
    private final BookingRepository bookingRepository;

    public CafeTableService(CafeTableRepository tableRepository, BookingRepository bookingRepository) {
        this.tableRepository = tableRepository;
        this.bookingRepository = bookingRepository;
    }

    @Transactional(readOnly = true)
    public List<CafeTable> getAllTables() {
        return tableRepository.findAllByOrderByTableNumberAsc();
    }

    @Transactional(readOnly = true)
    public List<CafeTable> getActiveTables() {
        return tableRepository.findByActiveTrueOrderByTableNumberAsc();
    }

    @Transactional(readOnly = true)
    public CafeTable getTable(Long id) {
        return tableRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Table", id));
    }

    @Transactional
    public CafeTable createTable(TableForm form) {
        if (tableRepository.existsByTableNumber(form.getTableNumber())) {
            throw new BusinessRuleException("tableNumber", "Table " + form.getTableNumber() + " already exists");
        }
        CafeTable table = new CafeTable(form.getTableNumber(), form.getSeats(), form.getArea());
        table.setActive(form.isActive());
        CafeTable saved = tableRepository.save(table);
        log.info("Created table {} (id={})", saved.getTableNumber(), saved.getId());
        return saved;
    }

    @Transactional
    public CafeTable updateTable(Long id, TableForm form) {
        // Load the existing row and change it, rather than creating a new object,
        // so that Hibernate issues an UPDATE instead of an INSERT.
        CafeTable table = getTable(id);
        if (tableRepository.existsByTableNumberAndIdNot(form.getTableNumber(), id)) {
            throw new BusinessRuleException("tableNumber", "Table " + form.getTableNumber() + " already exists");
        }
        table.setTableNumber(form.getTableNumber());
        table.setSeats(form.getSeats());
        table.setArea(form.getArea());
        table.setActive(form.isActive());
        log.info("Updated table id={}", id);
        return tableRepository.save(table);
    }

    @Transactional
    public void deleteTable(Long id) {
        CafeTable table = getTable(id);
        if (bookingRepository.existsByCafeTableId(id)) {
            // Deleting would break the foreign key from booking.table_id.
            throw new BusinessRuleException(
                    "Table " + table.getTableNumber() + " has bookings and cannot be deleted. Mark it inactive instead.");
        }
        tableRepository.delete(table);
        log.info("Deleted table {} (id={})", table.getTableNumber(), id);
    }
}
