package backend;

import javax.swing.*;
import javax.swing.table.TableModel; // the interface that DefaultTableModel
import java.awt.*;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet; // set that keeps its items sorted and without duplicates

public class SpendingChart extends JPanel {
    private final TableModel model; // data being charted, shared with the CSVViewer
    private final DrawingArea area = new DrawingArea(); // inner class that does the actual drawing
    private final JComboBox<String> currencyBox = new JComboBox<>();
    private static YearMonth yearMonth = YearMonth.now();
    private boolean updating = false; // a flag used to stop a feedback loop

    public SpendingChart(TableModel model) {
        super(new BorderLayout()); // Gives the panel a BorderLayout and stores the model.
        this.model = model;

        JButton prev = new JButton("<"); // defines button to go to the previous month
        JButton next = new JButton(">"); // defines button to go to the next month
        prev.addActionListener(_ -> { yearMonth = yearMonth.minusMonths(1); refresh(); }); // creates action for the prev button
        next.addActionListener(_ -> { yearMonth = yearMonth.plusMonths(1); refresh(); }); // creates action for the next button
        currencyBox.addActionListener(_ -> { if (!updating) refresh(); }); // creates action for the currencyBox

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT)); // Lays out the top bar left to right: <, label, >, currency picker, a spacer label, then the sum
        controls.add(prev);
        controls.add(next);
        controls.add(new JLabel("Weight Unit: "));
        controls.add(currencyBox);

        add(controls, BorderLayout.NORTH);
        add(area, BorderLayout.CENTER);

        model.addTableModelListener(_ -> refresh()); // Redraw whenever rows are added, edited or deleted
        refresh();
    }

    private int column(String name) { // Finds a column's index by header name, ignoring case. Returns -1 when not found
        for (int c = 0; c < model.getColumnCount(); c++) {
            if (model.getColumnName(c).equalsIgnoreCase(name)) return c;
        }
        return -1;
    }

    public void refresh() {
        int yearCol   = column("year"); // Lookup by name rather than position, so column order doesn't matter.
        int monthCol  = column("month");
        int dayCol    = column("day");
        int amountCol = column("weight");
        int currencyCol = column("unit");
        String notesCol = String.valueOf(column("notes"));

        TreeSet<String> found = new TreeSet<>(); // Rebuild the currency list from the data, keeping the current choice
        if (currencyCol >= 0) {
            for (int r = 0; r < model.getRowCount(); r++) {
                Object v = model.getValueAt(r, currencyCol);
                if (v != null && !v.toString().isBlank()) found.add(v.toString().trim());
            }
        }

        List<String> current = new ArrayList<>(); // Copies what the dropdown currently contains and compares it with what the data says
        for (int i = 0; i < currencyBox.getItemCount(); i++) current.add(currencyBox.getItemAt(i));

        if (!current.equals(new ArrayList<>(found))) {
            Object selected = currencyBox.getSelectedItem();
            updating = true;
            currencyBox.removeAllItems();
            found.forEach(currencyBox::addItem);
            if (selected != null && found.contains(selected.toString())) currencyBox.setSelectedItem(selected);
            updating = false;
        }
        String currency = (String) currencyBox.getSelectedItem();

        // Total spent per day of the chosen month
        double[] totals = new double[yearMonth.lengthOfMonth() + 1]; // index 1..days
        if (yearCol >= 0 && monthCol >= 0 && dayCol >= 0 && amountCol >= 0 && currency != null) {
            for (int r = 0; r < model.getRowCount(); r++) {
                try {
                    int y = Integer.parseInt(String.valueOf(model.getValueAt(r, yearCol)).trim());
                    int m = Integer.parseInt(String.valueOf(model.getValueAt(r, monthCol)).trim());
                    int d = Integer.parseInt(String.valueOf(model.getValueAt(r, dayCol)).trim());
                    if (!YearMonth.of(y, m).equals(yearMonth)) continue;
                    if (currencyCol >= 0 && !currency.equals(String.valueOf(model.getValueAt(r, currencyCol)).trim())) continue;
                    if (d < 1 || d > yearMonth.lengthOfMonth()) continue;
                    totals[d] += Double.parseDouble(String.valueOf(model.getValueAt(r, amountCol)).trim());
                } catch (NumberFormatException | java.time.DateTimeException ignored) {} // skip malformed rows
            }
        }
        area.setData(totals);
    }

    private static class DrawingArea extends JPanel {
        private double[] totals = new double[1];

        void setData(double[] totals) { // Stores the data and calls repaint(), which asks Swing to schedule a redraw
            this.totals = totals;
            repaint();
        }

        private static double niceMax(double max) { // Rounds the top of the y-axis up to a "round" number so the grid labels look clean
            if (max <= 0) return 1;

            double magnitude = Math.pow(10, Math.floor(Math.log10(max)));
            double n = max / magnitude;
            double nice = n <= 1 ? 1 : n <= 2 ? 2 : n <= 5 ? 5 : 10;
            return nice * magnitude;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0); // paints the background first
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int left = 65, right = 20, top = 20, bottom = 35; // Margins around the plot
            int pw = getWidth() - left - right, ph = getHeight() - top - bottom;
            if (pw <= 0 || ph <= 0) { g.dispose(); return; }

            int days = totals.length - 1;  // Days in the month, the largest daily total, then rounded up to a nice axis maximum
            double max = 0;
            for (double t : totals) max = Math.max(max, t);
            max = niceMax(max);

            Color text = getForeground();
            FontMetrics fm = g.getFontMetrics();


            for (int i = 0; i <= 5; i++) { // Horizontal grid lines and y-axis labels
                int y = top + ph - ph * i / 5;
                g.setColor(new Color(128, 128, 128, 60));
                g.drawLine(left, y, left + pw, y);
                String label = String.format("%.0f", max * i / 5);
                g.setColor(text);
                g.drawString(label, left - 8 - fm.stringWidth(label), y + fm.getAscent() / 2 - 1);
            }
            g.drawString(String.valueOf(yearMonth), 5, top - 6);

            double slot = pw / (double) days; // Bars
            int barW = (int) Math.max(2, slot * 0.6);
            int[] xs = new int[days];
            int[] ys = new int[days];

            for (int d = 1; d <= days; d++) {
                int cx = (int) (left + (d - 1) * slot + slot / 2);
                int barH = (int) Math.round(totals[d] / max * ph);
                xs[d - 1] = cx;
                ys[d - 1] = top + ph - barH;
                g.setColor(new Color(70, 130, 220, 150));
                g.fillRect(cx - barW / 2, ys[d - 1], barW, barH);
            }

            g.setColor(new Color(230, 120, 30)); // Line through the daily totals
            g.setStroke(new BasicStroke(2f));
            int prev = -1; // index of the last day that had data
            for (int i = 0; i < days; i++) {
                if (totals[i + 1] == 0) continue; // no entry, so skip this day

                if (prev >= 0) {
                    g.drawLine(xs[prev], ys[prev], xs[i], ys[i]);
                }
                g.fillOval(xs[i] - 3, ys[i] - 3, 6, 6);
                prev = i;
            }for (int i = 0; i < days; i++) g.fillOval(xs[i] - 3, ys[i] - 3, 6, 6);

            g.setStroke(new BasicStroke(1f)); // X-axis day labels (every day if there's room, otherwise every 5th)
            g.setColor(text);
            int step = slot >= 22 ? 1 : 5;

            for (int d = 1; d <= days; d++) {
                if (d != 1 && d % step != 0) continue;
                String label = String.valueOf(d);
                g.drawString(label, xs[d - 1] - fm.stringWidth(label) / 2, top + ph + fm.getAscent() + 6);
            }
            g.drawLine(left, top + ph, left + pw, top + ph);
            g.dispose();
        }
    }
}