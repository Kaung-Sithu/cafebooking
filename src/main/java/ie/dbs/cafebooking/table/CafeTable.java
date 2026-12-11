package ie.dbs.cafebooking.table;

import jakarta.persistence.*;

/**
 * A physical table in the café that customers can book.
 * The class is called CafeTable (and the DB table cafe_table) because
 * "table" is a reserved word in SQL.
 */
@Entity
@Table(name = "cafe_table")
public class CafeTable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "table_number", nullable = false, unique = true)
    private Integer tableNumber;

    @Column(nullable = false)
    private int seats;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TableArea area;

    /** Inactive tables stay in the database (for booking history) but cannot be booked. */
    @Column(nullable = false)
    private boolean active = true;

    public CafeTable() {
    }

    public CafeTable(Integer tableNumber, int seats, TableArea area) {
        this.tableNumber = tableNumber;
        this.seats = seats;
        this.area = area;
        this.active = true;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Integer getTableNumber() { return tableNumber; }
    public void setTableNumber(Integer tableNumber) { this.tableNumber = tableNumber; }

    public int getSeats() { return seats; }
    public void setSeats(int seats) { this.seats = seats; }

    public TableArea getArea() { return area; }
    public void setArea(TableArea area) { this.area = area; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    /** Convenience text for dropdowns, e.g. "Table 4 - 2 seats (Window)". */
    public String getDisplayName() {
        return "Table " + tableNumber + " - " + seats + " seats (" + area.getLabel() + ")";
    }
}
