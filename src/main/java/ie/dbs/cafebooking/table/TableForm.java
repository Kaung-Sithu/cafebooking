package ie.dbs.cafebooking.table;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * DTO for the create/edit table form.
 * Integer (not int) is used so that @NotNull can detect an empty field.
 */
public class TableForm {

    @NotNull(message = "Table number is required")
    @Min(value = 1, message = "Table number must be at least 1")
    @Max(value = 999, message = "Table number cannot exceed 999")
    private Integer tableNumber;

    @NotNull(message = "Number of seats is required")
    @Min(value = 1, message = "A table must have at least 1 seat")
    @Max(value = 12, message = "A table cannot have more than 12 seats")
    private Integer seats;

    @NotNull(message = "Please choose an area")
    private TableArea area;

    private boolean active = true;

    public TableForm() {
    }

    public static TableForm fromEntity(CafeTable table) {
        TableForm form = new TableForm();
        form.setTableNumber(table.getTableNumber());
        form.setSeats(table.getSeats());
        form.setArea(table.getArea());
        form.setActive(table.isActive());
        return form;
    }

    public Integer getTableNumber() { return tableNumber; }
    public void setTableNumber(Integer tableNumber) { this.tableNumber = tableNumber; }

    public Integer getSeats() { return seats; }
    public void setSeats(Integer seats) { this.seats = seats; }

    public TableArea getArea() { return area; }
    public void setArea(TableArea area) { this.area = area; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
