
package application;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Hashtable;
import java.util.TreeSet;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.stage.Stage;

public class Main extends Application {

	private TextField minField;
	private TextField maxField;
	private TextField quantityField;

	private Label latestLabel;
	private Label historyLabel;
	private Label statusLabel;

	private Button generateButton;

	private int completedRuns = 0;

	private Hashtable<Integer, String> runResults = new Hashtable<Integer, String>();

	@Override
	public void start(Stage primaryStage) {

		Label minLabel = new Label("Minimum Number:");
		Label maxLabel = new Label("Maximum Number:");
		Label quantityLabel = new Label("Quantity of Balls:");

		minField = new TextField();
		maxField = new TextField();
		quantityField = new TextField();

		generateButton = new Button("Generate Lotto Numbers");

		latestLabel = new Label("Latest Result:");
		historyLabel = new Label("Run History:");
		statusLabel = new Label("Status: Ready");

		historyLabel.setWrapText(true);
		latestLabel.setWrapText(true);
		statusLabel.setWrapText(true);

		generateButton.setOnAction(new EventHandler<ActionEvent>() {
			@Override
			public void handle(ActionEvent event) {
				generateLotto();
			}
		});

		GridPane grid = new GridPane();
		grid.setPadding(new Insets(20));
		grid.setHgap(10);
		grid.setVgap(15);

		grid.add(minLabel, 0, 0);
		grid.add(minField, 1, 0);

		grid.add(maxLabel, 0, 1);
		grid.add(maxField, 1, 1);

		grid.add(quantityLabel, 0, 2);
		grid.add(quantityField, 1, 2);

		grid.add(generateButton, 1, 3);
		grid.add(latestLabel, 0, 4, 2, 1);
		grid.add(historyLabel, 0, 5, 2, 1);
		grid.add(statusLabel, 0, 6, 2, 1);

		Scene scene = new Scene(grid, 550, 400);

		primaryStage.setTitle("JavaFX Lotto Number Generator");
		primaryStage.setScene(scene);
		primaryStage.show();
	}

	private void generateLotto() {

		if (completedRuns >= 5) {
			statusLabel.setText("Status: Maximum of 5 runs reached.");
			return;
		}

		int minimum;
		int maximum;
		int quantity;

		try {
			minimum = Integer.parseInt(minField.getText().trim());
			maximum = Integer.parseInt(maxField.getText().trim());
			quantity = Integer.parseInt(quantityField.getText().trim());

		} catch (NumberFormatException e) {
			statusLabel.setText("Status: Please enter valid whole numbers.");
			return;
		}

		if (minimum < 0 || minimum > 100 || maximum < 0 || maximum > 100) {

			statusLabel.setText("Status: Numbers must be between 0 and 100.");
			return;
		}

		if (minimum > maximum) {
			statusLabel.setText("Status: Minimum cannot exceed maximum.");
			return;
		}

		if (quantity <= 0) {
			statusLabel.setText("Status: Quantity must be greater than zero.");
			return;
		}

		if (quantity > maximum - minimum + 1) {
			statusLabel.setText("Status: Quantity exceeds available unique numbers.");
			return;
		}

		final int min = minimum;
		final int max = maximum;
		final int balls = quantity;

		generateButton.setDisable(true);
		statusLabel.setText("Status: Generating and saving...");

		Runnable task = new Runnable() {

			@Override
			public void run() {

				try {
					SecureRandom random = new SecureRandom();

					TreeSet<Integer> numbers = new TreeSet<Integer>();

					while (numbers.size() < balls) {
						int number = random.nextInt(max - min + 1) + min;
						numbers.add(number);
					}

					StringBuilder result = new StringBuilder();

					for (int number : numbers) {
						if (result.length() > 0) {
							result.append(", ");
						}
						result.append(number);
					}

					final String generatedNumbers = result.toString();

					saveToDatabase(min, max, balls, generatedNumbers);

					Platform.runLater(new Runnable() {
						@Override
						public void run() {

							completedRuns++;

							runResults.put(completedRuns, generatedNumbers);

							latestLabel.setText("Latest Result: " + generatedNumbers);

							StringBuilder history = new StringBuilder("Run History:\n");

							for (int i = 1; i <= completedRuns; i++) {
								history.append("Run ").append(i).append(": ").append(runResults.get(i)).append("\n");
							}

							historyLabel.setText(history.toString());

							statusLabel.setText("Status: Run " + completedRuns + " saved successfully.");

							if (completedRuns == 5) {
								generateButton.setDisable(true);
								statusLabel.setText("Status: 5 runs completed. Maximum reached.");
							} else {
								generateButton.setDisable(false);
							}
						}
					});

				} catch (Exception e) {

					Platform.runLater(new Runnable() {
						@Override
						public void run() {
							statusLabel.setText("Status: Could not save draw. " + e.getMessage());

							generateButton.setDisable(false);
						}
					});
				}
			}
		};

		Thread thread = new Thread(task);
		thread.start();
	}

	private void saveToDatabase(int minimum, int maximum, int quantity, String numbers) throws SQLException {

		String url = "jdbc:mysql://localhost:3306/lotto_db";
		String user = "root";
		String password = System.getenv("LOTTO_DB_PASSWORD");

		String sql = "INSERT INTO lotto_results " + "(minimum_number, maximum_number, quantity, "
				+ "generated_numbers) VALUES (?, ?, ?, ?)";

		try (Connection conn = DriverManager.getConnection(url, user, password);
				PreparedStatement stmt = conn.prepareStatement(sql)) {

			stmt.setInt(1, minimum);
			stmt.setInt(2, maximum);
			stmt.setInt(3, quantity);
			stmt.setString(4, numbers);

			int rows = stmt.executeUpdate();

			if (rows != 1) {
				throw new SQLException("Draw was not saved.");
			}
		}
	}

	public static void main(String[] args) {
		launch(args);
	}
}
