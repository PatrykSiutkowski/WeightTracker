package frontend;

import backend.SpendingChart;
import backend.WriteToCSV;

import javax.swing.*;   // GUI components
import java.awt.*;  // layout manager
import java.io.IOException; //
import java.nio.file.Path;

public class DataEntryDisplay {
    static CSVViewer viewer;

    static void main() {
        SwingUtilities.invokeLater(DataEntryDisplay::createAndShowGui); // Swing isn't thread-safe, so GUI is run through EDT
    } // DataEntryDisplay::createAndShowGui is shorthand for ()-> createAndShowGui()

    private static void createAndShowGui() {
        JFrame frame = new JFrame("Weight Tracker"); // Create GUI frame with given title
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE); // Add X to the top of the window

        JTextField amountField = new JTextField(15);
        JButton submitButton = new JButton("Submit");

        String[] weightUnit = {"KG", "LBS"};
        JComboBox<String> weightBox = new JComboBox<>(weightUnit);
        JPanel enterUnit = new JPanel(new FlowLayout(FlowLayout.LEFT)); // Dropdown menu for currencies
        enterUnit.add(new JLabel("Currency:"));
        enterUnit.add(weightBox);

        JPanel enterWeight = new JPanel(new FlowLayout(FlowLayout.LEFT)); // Text field to enter amount
        enterWeight.add(new JLabel("Weight:"));
        enterWeight.add(amountField);

        JTextField locationField = new JTextField(15); // Single-line text box, roughly 15 characters wide
        JPanel enterLocation = new JPanel(new FlowLayout(FlowLayout.LEFT)); // Text field to enter location
        enterLocation.add(new JLabel("Notes:"));
        enterLocation.add(locationField);

        JPanel form = new JPanel(); // Stack the rows horizontally
        form.setLayout(new BoxLayout(form, BoxLayout.X_AXIS));
        form.add(enterWeight);
        form.add(enterLocation);
        form.add(enterUnit);

        JPanel bottom = new JPanel(new FlowLayout());
        bottom.add(submitButton);

        Runnable submitAction = () -> { // Runs when the button is clicked or Enter is pressed in the last field
            String unit = (String) weightBox.getSelectedItem();
            String notes = locationField.getText().trim();

            try {
                double weight = Double.parseDouble(amountField.getText().trim());
                processData(weight, unit, notes);
                viewer.reload();
                amountField.setText("");
                weightBox.setSelectedIndex(0);

            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(frame,
                        "Amount must be a number.",
                        "Invalid input",
                        JOptionPane.ERROR_MESSAGE);

            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        };

        submitButton.addActionListener(_ -> submitAction.run());
        amountField.addActionListener(_ -> submitAction.run());

        JPanel top = new JPanel(new BorderLayout());
        top.add(form, BorderLayout.NORTH);
        top.add(bottom, BorderLayout.CENTER);


        try {
            viewer = new CSVViewer(Path.of("database/weight.csv"));
        } catch (IOException e) {
            JOptionPane.showMessageDialog(null, "Could not read file: " + e.getMessage());
            return;
        }
        viewer.setPreferredSize(new Dimension(700, 250));
        SpendingChart chart = new SpendingChart(viewer.getTableModel());
        chart.setPreferredSize(new Dimension(700, 300));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, viewer, chart);
        split.setResizeWeight(0.5);

        frame.add(top, BorderLayout.NORTH);
        frame.add(split, BorderLayout.CENTER);   // table above, chart below
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    private static void processData(double weight, String unit, String notes) throws IOException {
        WriteToCSV.addTransaction(weight, unit, notes);
    }
}