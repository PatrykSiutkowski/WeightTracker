package backend;

import java.io.BufferedWriter;  // buffers text in memory, more efficient than writing character by character.
import java.io.IOException; // check exceptions thrown when file operations fail
import java.nio.file.Files; // utility methods for file work
import java.nio.file.Path;  // interface to represents a file location
import java.nio.file.Paths; // utility to create Path objects
import java.nio.file.StandardOpenOption;    // flags that control how a file is opened
import java.time.LocalDate; // today's date without a time
import java.time.format.DateTimeFormatter;  // tool to format date to text

public class WriteToCSV {
    record Transaction(double weight, String unit, String notes) {}
    static Path pathToDatabase = Paths.get("database/weight.csv");

    public static void addTransaction(double weight, String unit, String notes) throws IOException {
        Transaction t = new Transaction(weight, unit, notes);
        boolean writeHeader = !Files.exists(pathToDatabase) || Files.size(pathToDatabase) == 0; // Write the header only if the file is missing or empty

        try (BufferedWriter writer = Files.newBufferedWriter(pathToDatabase, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) { // create file if it doesn't exist, append to the end instead of overwriting
            if (writeHeader) {  // Write the column names at the header
                writer.write("year,month,day,weight,unit,notes");
                writer.newLine();
            }

            DateTimeFormatter year  = DateTimeFormatter.ofPattern("yyyy");
            DateTimeFormatter month = DateTimeFormatter.ofPattern("MM");
            DateTimeFormatter day   = DateTimeFormatter.ofPattern("dd");

            LocalDate date = LocalDate.now();

            writer.write(
                    date.format(year) + ","
                    + date.format(month) + ","
                    + date.format(day) + ","
                    + t.weight + ","
                    + t.unit + ","
                    + t.notes);
            writer.newLine();
        }
    }
}