// Import Statements
import java.sql.*;
import javax.swing.*;
import java.awt.event.*;
import com.twilio.Twilio;
import com.twilio.rest.api.v2010.account.Message;
import com.twilio.type.PhoneNumber;

public class TrainTicketBookingSystem extends JFrame {

    // Twilio SMS Credentials (update with your own)
    public static final String ACCOUNT_SID = "your_account_sid_here";
    public static final String AUTH_TOKEN = "your_auth_token_here";
    public static final String FROM_PHONE = "your_twilio_phone_number_here";

    // Database Connection
    static final String DB_URL = "jdbc:mysql://localhost:3306/trainbooking";
    static final String DB_USER = "root";
    static final String DB_PASS = "password"; // change your db password

    // GUI Components
    JTextField userIdField, trainIdField, seatsField;
    JButton bookButton;
    JTextArea outputArea;

    public TrainTicketBookingSystem() {
        setTitle("Train Ticket Booking System");
        setSize(400, 400);
        setLayout(null);

        JLabel userIdLabel = new JLabel("User ID:");
        userIdLabel.setBounds(20, 20, 100, 30);
        add(userIdLabel);

        userIdField = new JTextField();
        userIdField.setBounds(140, 20, 200, 30);
        add(userIdField);

        JLabel trainIdLabel = new JLabel("Train ID:");
        trainIdLabel.setBounds(20, 70, 100, 30);
        add(trainIdLabel);

        trainIdField = new JTextField();
        trainIdField.setBounds(140, 70, 200, 30);
        add(trainIdField);

        JLabel seatsLabel = new JLabel("Seats (eg: A1,A2):");
        seatsLabel.setBounds(20, 120, 150, 30);
        add(seatsLabel);

        seatsField = new JTextField();
        seatsField.setBounds(140, 120, 200, 30);
        add(seatsField);

        bookButton = new JButton("Book Ticket");
        bookButton.setBounds(100, 180, 200, 30);
        add(bookButton);

        outputArea = new JTextArea();
        outputArea.setBounds(20, 230, 340, 120);
        add(outputArea);

        bookButton.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                bookTicket();
            }
        });

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setVisible(true);
    }

    private void bookTicket() {
        int userId = Integer.parseInt(userIdField.getText());
        int trainId = Integer.parseInt(trainIdField.getText());
        String seatNumbers = seatsField.getText();

        try (Connection conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS)) {
            
            conn.setAutoCommit(false); // Start transaction

            // Check if seats are available
            PreparedStatement ps1 = conn.prepareStatement("SELECT Seats_available FROM trains WHERE Train_id = ?");
            ps1.setInt(1, trainId);
            ResultSet rs = ps1.executeQuery();

            if (rs.next()) {
                int availableSeats = rs.getInt("Seats_available");
                int seatsRequested = seatNumbers.split(",").length;

                if (availableSeats >= seatsRequested) {
                    // Insert booking
                    PreparedStatement ps2 = conn.prepareStatement("INSERT INTO bookings(User_id, Train_id, Number_of_seats, Booking_seats, Booking_status) VALUES (?, ?, ?, ?, ?)");
                    ps2.setInt(1, userId);
                    ps2.setInt(2, trainId);
                    ps2.setInt(3, seatsRequested);
                    ps2.setString(4, seatNumbers);
                    ps2.setString(5, "CONFIRMED");
                    ps2.executeUpdate();

                    // Update train seats
                    PreparedStatement ps3 = conn.prepareStatement("UPDATE trains SET Seats_available = Seats_available - ? WHERE Train_id = ?");
                    ps3.setInt(1, seatsRequested);
                    ps3.setInt(2, trainId);
                    ps3.executeUpdate();

                    conn.commit(); // Commit transaction

                    outputArea.setText("Ticket booked successfully!\nSending SMS...");
                    sendBookingSMS(conn, userId, trainId, seatNumbers);
                    outputArea.append("\nSMS Sent Successfully!");

                } else {
                    outputArea.setText("Not enough seats available!");
                }
            } else {
                outputArea.setText("Train ID not found!");
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            outputArea.setText("Error: " + ex.getMessage());
        }
    }

    public static void sendBookingSMS(Connection conn, int userId, int trainId, String seatNumbers) throws SQLException {
        String sql = "SELECT u.name, u.Phone_number, t.train_name FROM users u, trains t WHERE u.User_id = ? AND t.Train_id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, userId);
        pstmt.setInt(2, trainId);
        ResultSet rs = pstmt.executeQuery();

        if (rs.next()) {
            String name = rs.getString("name");
            String phone = rs.getString("Phone_number");
            String trainName = rs.getString("train_name");

            Twilio.init(ACCOUNT_SID, AUTH_TOKEN);

            Message message = Message.creator(
                    new PhoneNumber(phone),
                    new PhoneNumber(FROM_PHONE),
                    "Hello " + name + ", your booking for train " + trainName + " is confirmed! Seats: " + seatNumbers
            ).create();

            System.out.println("SMS sent to " + phone);
        }
    }

    public static void main(String[] args) {
        new TrainTicketBookingSystem();
    }
}
