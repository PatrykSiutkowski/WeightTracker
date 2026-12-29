package frontend;

import javax.swing.*;
import javax.swing.table.DefaultTableModel; // subpackage of javax.swing which covers data storage in table
import java.awt.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class CSVViewer extends JPanel { // Extends JPanel, so the viewer itself is a component you can drop into any window

    private final Path csvFile;
    private final DefaultTableModel model = new DefaultTableModel(); // holds the actual data in a table
    private final JTable table = new JTable(model); // visual grid displays whatever the model contains, you can change data through the model and the table updates itself

    public CSVViewer(Path csvFile) throws IOException {
        super(new BorderLayout()); // super(...) comes first and gives panel BorderLayout
        this.csvFile = csvFile; // this.csvFile distinguishes the field from the parameter of the same name
        load(); // fills the model from disk

        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS); // columns resize to fill window width
        table.setAutoCreateRowSorter(true); // Clicking a column header sorts by it
        table.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE); // Keep a half-typed edit when focus moves elsewhere

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT)); // Align a button to the right hand side

        JButton saveButton = new JButton("Save"); // Define Save Button
        saveButton.addActionListener(_ -> save()); // After pressing saveButton enact save() method
        buttonPanel.add(saveButton); // Create Save Button

        JButton deleteButton = new JButton("Delete selected"); // Define Delete Button
        deleteButton.addActionListener(_ -> deleteSelected()); // After pressing saveButton enact deleteSelected() method
        buttonPanel.add(deleteButton); // Create Save Button

        add(new JScrollPane(table), BorderLayout.CENTER); // wraps the table
        add(buttonPanel, BorderLayout.SOUTH); // button the buttons on the bottom
    }

    public void reload() { // Empties the model, then reloads from disk so up-to-date data is displays
        model.setRowCount(0);
        model.setColumnCount(0);

        try { // try catch loop that tries to load the database
            load();
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Could not read file: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void load() throws IOException {
        List<String> lines = Files.readAllLines(csvFile, StandardCharsets.UTF_8); // Reads the whole file into a list of lines.
        if (lines.isEmpty()) return; // Empty file means nothing to do.

        for (String header : parseLine(lines.getFirst())) { // extracts first row into the header
            model.addColumn(header);
        }
//        String header : parseLine(lines.getFirst() is shorthand for:
//        List<String> headers = parseLine(lines.getFirst());
//        for (int i = 0; i < headers.size(); i++) {
//            String header = headers.get(i);
//            model.addColumn(header);
//        }

        for (String line : lines.subList(1, lines.size())) { // view every line except the header.
            List<String> row = parseLine(line);
            while (model.getColumnCount() < row.size()) {
                model.addColumn("");
            }
            model.addRow(row.toArray());
        }
    }

    private void deleteSelected() { // Delete Selected Data Entry
        if (table.isEditing()) { // If a cell is mid-edit, commit it first so it doesn't interfere.
            table.getCellEditor().stopCellEditing();
        }

        int[] viewRows = table.getSelectedRows(); // Gets the selected row positions as displayed.
        if (viewRows.length == 0) { // Handler for when nothing is selected
            JOptionPane.showMessageDialog(this, "Select a row to delete first.");
            return;
        }

        int choice = JOptionPane.showConfirmDialog(this,
                "Delete " + viewRows.length + " selected entr" + (viewRows.length == 1 ? "y" : "ies") + "?", // ternary : handles the plural ("entry" vs "entries")
                "Confirm delete", JOptionPane.YES_NO_OPTION);
        if (choice != JOptionPane.YES_OPTION) return;
//      ternary "y" : "ies" is shorthand for:
//        String suffix;
//        if (count == 1) {
//            suffix = "y";
//        } else {
//            suffix = "ies";
//        }

        int[] modelRows = new int[viewRows.length]; // Convert to model indices so that the rows can be resorted
        for (int i = 0; i < viewRows.length; i++) {
            modelRows[i] = table.convertRowIndexToModel(viewRows[i]);
        }

        Arrays.sort(modelRows); // Remove from the highest index down so earlier removals don't shift later ones
        for (int i = modelRows.length - 1; i >= 0; i--) {
            model.removeRow(modelRows[i]);
        }

        save(); // write changes to file
    }

    private void save() {
        if (table.isEditing()) { // Commit the cell that is still being edited, if any
            table.getCellEditor().stopCellEditing();
        }

        List<String> lines = new ArrayList<>();
        int columns = model.getColumnCount();

        if (columns > 0) {
            List<String> header = new ArrayList<>();
            for (int c = 0; c < columns; c++) {
                header.add(escape(model.getColumnName(c)));
            }
            lines.add(String.join(",", header));

            for (int r = 0; r < model.getRowCount(); r++) {
                List<String> row = new ArrayList<>();
                for (int c = 0; c < columns; c++) {
                    row.add(escape(model.getValueAt(r, c)));
                }
                lines.add(String.join(",", row));
            }
        }

        try {
            Files.write(csvFile, lines, StandardCharsets.UTF_8);
            JOptionPane.showMessageDialog(this, "Saved.");
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Could not save file: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public DefaultTableModel getTableModel() {
        return model;
    }

    private static String escape(Object value) { // Quotes a value if it contains a comma, quote or line break
        String text = value == null ? "" : value.toString();
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }

    private static List<String> parseLine(String line) { // Walks the line one character at a time, tracking whether we're inside a quoted field.
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);

            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                fields.add(field.toString());
                field.setLength(0);
            } else {
                field.append(c);
            }
        }
        fields.add(field.toString());
        return fields;
    }

//    static void main() {
//        SwingUtilities.invokeLater(() -> {
//            try {
//                JFrame frame = new JFrame("CSV Viewer");
//                frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
//                frame.add(new CSVViewer(Path.of("database/transactions.csv")));
//                frame.setSize(800, 500);
//                frame.setLocationRelativeTo(null);
//                frame.setVisible(true);
//            } catch (IOException e) {
//                JOptionPane.showMessageDialog(null, "Could not read file: " + e.getMessage());
//            }
//        });
//    }
}
