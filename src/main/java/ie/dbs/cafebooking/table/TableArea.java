package ie.dbs.cafebooking.table;

/**
 * Where a table is located in the café.
 * Stored as text (e.g. "WINDOW") using @Enumerated(EnumType.STRING).
 */
public enum TableArea {
    INDOOR("Indoor"),
    WINDOW("Window"),
    TERRACE("Terrace");

    private final String label;

    TableArea(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
