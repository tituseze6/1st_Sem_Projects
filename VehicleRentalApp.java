import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.event.AncestorEvent;
import javax.swing.event.AncestorListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public class VehicleRentalApp extends JFrame {

    private CardLayout cardLayout;
    private JPanel mainPanel;
    private String currentUser = "Guest User";

    // --- DATA MODELS ---
    class Vehicle {
        String id, name, category, imageUrl;
        int priceHr, priceDay;
        Vehicle(String id, String name, String category, int priceHr, int priceDay, String imageUrl) {
            this.id = id; this.name = name; this.category = category;
            this.priceHr = priceHr; this.priceDay = priceDay; this.imageUrl = imageUrl;
        }
    }

    class Booking {
        String bookingId, bookedBy;
        Vehicle vehicle;
        Date dateObj;
        String dateStr, durationStr;
        boolean isFullDay;
        int startHour, endHour, totalCost;
        
        Booking(String bookingId, String bookedBy, Vehicle v, Date dateObj, String dateStr, boolean isFullDay, int startHour, int endHour, int cost, String durationStr) {
            this.bookingId = bookingId; this.bookedBy = bookedBy; this.vehicle = v;
            this.dateObj = dateObj; this.dateStr = dateStr; this.isFullDay = isFullDay;
            this.startHour = startHour; this.endHour = endHour; this.totalCost = cost;
            this.durationStr = durationStr;
        }
    }

    // Central Databases
    private List<Vehicle> masterFleet = new ArrayList<>();
    private List<Booking> allBookings = new ArrayList<>();
    
    // --- NEW: Authentication Databases ---
    private Map<String, String> userCredentials = new HashMap<>();
    private Map<String, String> adminCredentials = new HashMap<>();

    // UI Panels
    private JPanel rentContainer; 
    private JPanel myBookingsContainer;
    private CardLayout userDashboardCardLayout;
    private JPanel userDashboardCards;

    private Date userSelectedBookingDate = new Date(); 
    private Date adminSelectedDate = new Date(); 

    // Admin Dashboard Live Data
    private DefaultTableModel adminBookingsTableModel;
    private DefaultTableModel adminInventoryTableModel;
    private JLabel adminTotalRevenueLabel;
    private JLabel adminCurrentlyBookedLabel;
    private JLabel adminDailySummaryLabel;
    
    private int totalRevenueAmt = 0; 
    private int currentlyBookedAmt = 0;
    private int nextBookingId = 1046;

    // --- MODERN COLOR PALETTE ---
    private final Color COLOR_BG = new Color(240, 242, 245);
    private final Color COLOR_CARD = Color.WHITE;
    private final Color COLOR_PRIMARY = new Color(67, 97, 238);
    private final Color COLOR_ADMIN = new Color(43, 45, 66);
    private final Color COLOR_TEXT = new Color(33, 37, 41);
    private final Color COLOR_TEXT_MUTED = new Color(108, 117, 125);
    private final Color COLOR_BORDER = new Color(206, 212, 218);
    private final Color COLOR_SUCCESS = new Color(46, 204, 113);
    private final Color COLOR_DANGER = new Color(231, 76, 60);

    private final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 28);
    private final Font FONT_SUBTITLE = new Font("Segoe UI", Font.PLAIN, 14);
    private final Font FONT_LABEL = new Font("Segoe UI", Font.BOLD, 13);
    private final Font FONT_INPUT = new Font("Segoe UI", Font.PLAIN, 14);

    public VehicleRentalApp() {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } 
        catch (Exception e) { e.printStackTrace(); }

        setTitle("Drive & Go - Vehicle Rentals");
        setSize(1100, 800);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        getContentPane().setBackground(COLOR_BG);

        initializeData();
        setupAdminDataModels();

        cardLayout = new CardLayout();
        mainPanel = new JPanel(cardLayout);
        mainPanel.setBackground(COLOR_BG);

        mainPanel.add(createAuthWrapper(createUserLoginPanel()), "USER_LOGIN");
        mainPanel.add(createAuthWrapper(createRegisterPanel()), "REGISTER");
        mainPanel.add(createAuthWrapper(createAdminLoginPanel()), "ADMIN_LOGIN");
        mainPanel.add(createAuthWrapper(createAdminRegisterPanel()), "ADMIN_REGISTER");
        mainPanel.add(createUserDashboardPanel(), "USER_DASHBOARD");
        mainPanel.add(createAdminDashboardPanel(), "ADMIN_DASHBOARD");

        add(mainPanel);
    }

    private void initializeData() {
        // Pre-load default users for testing
        userCredentials.put("johndoe", "pass1234");
        adminCredentials.put("admin", "admin1234");

        masterFleet.add(new Vehicle("V-01", "Tesla Model 3", "Electric Luxury", 15, 120, "https://images.unsplash.com/photo-1560958089-b8a1929cea89?w=200&h=120&fit=crop"));
        masterFleet.add(new Vehicle("V-02", "Ford Mustang", "Sports Car", 18, 150, "https://images.unsplash.com/photo-1584345604476-8ec5e12e42dd?w=200&h=120&fit=crop"));
        masterFleet.add(new Vehicle("V-03", "BMW 3 Series", "Luxury Sedan", 18, 140, "https://images.unsplash.com/photo-1555215695-3004980ad54e?w=200&h=120&fit=crop"));
        masterFleet.add(new Vehicle("V-04", "Toyota RAV4", "SUV", 10, 70, "https://images.unsplash.com/photo-1621007947382-bb3c3994e3fd?w=200&h=120&fit=crop"));
        masterFleet.add(new Vehicle("V-05", "Honda Civic", "Standard Sedan", 9, 60, "https://images.unsplash.com/photo-1533473359331-0135ef1b58bf?w=200&h=120&fit=crop"));
        masterFleet.add(new Vehicle("V-06", "Jeep Wrangler", "Off-Road SUV", 14, 95, "https://images.unsplash.com/photo-1559416523-140ddc3d238c?w=200&h=120&fit=crop"));
        masterFleet.add(new Vehicle("V-07", "Audi A4", "Luxury Sedan", 16, 130, "https://images.unsplash.com/photo-1603584173870-7f23fdae1b7a?w=200&h=120&fit=crop"));
        masterFleet.add(new Vehicle("V-08", "Toyota Camry", "Standard Sedan", 9, 65, "https://images.unsplash.com/photo-1621007947382-bb3c3994e3fd?w=200&h=120&fit=crop"));
        masterFleet.add(new Vehicle("V-09", "Hyundai Tucson", "Mid-size SUV", 12, 85, "https://images.unsplash.com/photo-1519641471654-76ce0107ad1b?w=200&h=120&fit=crop"));
        masterFleet.add(new Vehicle("V-10", "Ford F-150", "Pickup Truck", 14, 110, "https://images.unsplash.com/photo-1559416523-140ddc3d238c?w=200&h=120&fit=crop"));
        masterFleet.add(new Vehicle("V-11", "Tesla Model Y", "Electric SUV", 16, 125, "https://images.unsplash.com/photo-1560958089-b8a1929cea89?w=200&h=120&fit=crop"));

        Date today = new Date();
        String dateStr = new SimpleDateFormat("MMM dd, yyyy").format(today);
        allBookings.add(new Booking("#B-1042", "Sarah Jenkins", masterFleet.get(0), today, dateStr, true, 0, 24, 120, "Full Day"));
        allBookings.add(new Booking("#B-1043", "Marcus Aurelius", masterFleet.get(1), today, dateStr, true, 0, 24, 150, "Full Day"));
        allBookings.add(new Booking("#B-1044", "Emily Davis", masterFleet.get(3), today, dateStr, true, 0, 24, 70, "Full Day"));
        allBookings.add(new Booking("#B-1045", "johndoe", masterFleet.get(4), today, dateStr, false, 9, 12, 180, "09:00 AM - 12:00 PM (3 hrs)"));
    }

    private void setupAdminDataModels() {
        adminBookingsTableModel = new DefaultTableModel(new String[]{"Booking ID", "Booked By", "Car Selected", "Date Booked", "Duration / Slot", "Revenue"}, 0) {
            public boolean isCellEditable(int row, int column) { return false; }
        };
        
        for(Booking b : allBookings) {
            adminBookingsTableModel.addRow(new Object[]{b.bookingId, b.bookedBy, b.vehicle.name, b.dateStr, b.durationStr, "$" + b.totalCost + ".00"});
            totalRevenueAmt += b.totalCost;
            currentlyBookedAmt++;
        }
        
        adminInventoryTableModel = new DefaultTableModel(new String[]{"Car ID", "Make & Model", "Price / Day", "Status"}, 0) {
            public boolean isCellEditable(int row, int column) { return false; }
        };
        
        refreshAdminInventoryTable(adminSelectedDate);
    }

    private void refreshAdminInventoryTable(Date date) {
        adminInventoryTableModel.setRowCount(0); 
        int availableCount = 0;
        int bookedCount = 0;

        for (Vehicle v : masterFleet) {
            List<Booking> dayBookings = new ArrayList<>();
            for (Booking b : allBookings) {
                if (b.vehicle.id.equals(v.id) && isSameDay(b.dateObj, date)) {
                    dayBookings.add(b);
                }
            }

            String statusStr = "Available";
            if (!dayBookings.isEmpty()) {
                bookedCount++;
                boolean fullDay = dayBookings.stream().anyMatch(b -> b.isFullDay);
                if (fullDay) {
                    statusStr = "Booked (Full Day)";
                } else {
                    List<String> slots = new ArrayList<>();
                    for(Booking b : dayBookings) {
                        slots.add(formatTime(b.startHour) + " - " + formatTime(b.endHour));
                    }
                    statusStr = "Booked (" + String.join(", ", slots) + ")";
                }
            } else {
                availableCount++;
            }

            adminInventoryTableModel.addRow(new Object[]{v.id, v.name, "$" + v.priceDay + ".00", statusStr});
        }
        
        if (adminDailySummaryLabel != null) {
            adminDailySummaryLabel.setText("Available: " + availableCount + "  |  Booked: " + bookedCount);
        }
    }

    // ================= 1-4. AUTH SCREENS =================
    private JPanel createAuthWrapper(JPanel card) {
        JPanel wrapper = new JPanel(new GridBagLayout()); wrapper.setBackground(COLOR_BG); wrapper.add(card); return wrapper;
    }

    private JPanel createUserLoginPanel() {
        JPanel panel = createWhiteCard(); GridBagConstraints gbc = createGbc();
        panel.add(createTitle("Drive & Go Rentals"), gbc); panel.add(createSubtitle("Please log in to manage your bookings"), gbc);
        panel.add(Box.createRigidArea(new Dimension(0, 10)), gbc);
        
        JTextField usernameField = createStyledTextField(); JPasswordField passwordField = createStyledPasswordField();
        panel.add(createLabeledField("Username", usernameField), gbc); panel.add(createLabeledField("Password", passwordField), gbc);
        
        JButton loginBtn = createPrimaryButton("Sign In", COLOR_PRIMARY);
        loginBtn.addActionListener(e -> {
            String uname = usernameField.getText().trim();
            String pass = new String(passwordField.getPassword());
            
            // --- NEW: LOGIN VALIDATION ---
            if (userCredentials.containsKey(uname) && userCredentials.get(uname).equals(pass)) {
                currentUser = uname;
                refreshAvailableCarsUI(); 
                cardLayout.show(mainPanel, "USER_DASHBOARD");
            } else {
                showError("Login Failed: User does not exist or incorrect password.");
            }
        });
        
        setAsDefaultButton(panel, loginBtn);
        
        panel.add(Box.createRigidArea(new Dimension(0, 10)), gbc); panel.add(loginBtn, gbc);
        JButton regBtn = createLinkButton("Don't have an account? Register here", COLOR_PRIMARY); regBtn.addActionListener(e -> cardLayout.show(mainPanel, "REGISTER")); panel.add(regBtn, gbc);
        panel.add(Box.createRigidArea(new Dimension(0, 20)), gbc);
        JButton adminBtn = createLinkButton("Admin Login Portal \u2192", COLOR_TEXT_MUTED); adminBtn.addActionListener(e -> cardLayout.show(mainPanel, "ADMIN_LOGIN")); panel.add(adminBtn, gbc);
        
        return panel;
    }

    private JPanel createRegisterPanel() {
        JPanel panel = createWhiteCard(); GridBagConstraints gbc = createGbc();
        panel.add(createTitle("Create Account"), gbc);
        JTextField nameField = createStyledTextField(); JTextField usernameField = createStyledTextField(); JPasswordField passwordField = createStyledPasswordField();
        
        JLabel passHint = new JLabel("Min 8 chars, combination of letters and numbers");
        passHint.setFont(new Font("Segoe UI", Font.ITALIC, 11));
        passHint.setForeground(COLOR_TEXT_MUTED);
        
        panel.add(createLabeledField("Full Name", nameField), gbc); panel.add(createLabeledField("Choose Username", usernameField), gbc); panel.add(createLabeledField("Password", passwordField), gbc);
        
        gbc.insets = new Insets(0, 5, 15, 5);
        panel.add(passHint, gbc);
        gbc.insets = new Insets(5, 5, 15, 5);
        
        JButton registerBtn = createPrimaryButton("Register", COLOR_PRIMARY);
        registerBtn.addActionListener(e -> {
            String uname = usernameField.getText().trim();
            String pass = new String(passwordField.getPassword());
            
            if (uname.isEmpty()) {
                showError("Username cannot be empty.");
                return;
            }
            if (userCredentials.containsKey(uname)) {
                showError("Registration Failed: Username already exists.");
                return;
            }
            
            // --- NEW: PASSWORD VALIDATION & REGISTRATION ---
            if (isValidPassword(pass)) { 
                userCredentials.put(uname, pass);
                JOptionPane.showMessageDialog(this, "Registration Successful! Please login."); 
                cardLayout.show(mainPanel, "USER_LOGIN"); 
            } else { 
                showError("Password must be at least 8 characters long and contain a combination of letters and numbers."); 
            }
        });
        
        setAsDefaultButton(panel, registerBtn);
        
        panel.add(registerBtn, gbc);
        JButton backBtn = createLinkButton("\u2190 Back to Login", COLOR_TEXT_MUTED); backBtn.addActionListener(e -> cardLayout.show(mainPanel, "USER_LOGIN")); panel.add(backBtn, gbc);
        
        return panel;
    }

    private JPanel createAdminLoginPanel() {
        JPanel panel = createWhiteCard(); GridBagConstraints gbc = createGbc();
        panel.add(createTitle("Admin Portal"), gbc);
        JTextField adminIdField = createStyledTextField(); JPasswordField adminPassField = createStyledPasswordField();
        panel.add(createLabeledField("Admin ID", adminIdField), gbc); panel.add(createLabeledField("Admin Password", adminPassField), gbc);
        
        JButton accessBtn = createPrimaryButton("Access Dashboard", COLOR_ADMIN); 
        accessBtn.addActionListener(e -> {
            String uname = adminIdField.getText().trim();
            String pass = new String(adminPassField.getPassword());
            
            // --- NEW: ADMIN LOGIN VALIDATION ---
            if (adminCredentials.containsKey(uname) && adminCredentials.get(uname).equals(pass)) {
                cardLayout.show(mainPanel, "ADMIN_DASHBOARD");
            } else {
                showError("Access Denied: Admin user does not exist or incorrect password.");
            }
        });
        
        setAsDefaultButton(panel, accessBtn);
        
        panel.add(accessBtn, gbc);
        JButton regAdminBtn = createLinkButton("Register new Admin", COLOR_PRIMARY); regAdminBtn.addActionListener(e -> cardLayout.show(mainPanel, "ADMIN_REGISTER")); panel.add(regAdminBtn, gbc);
        JButton backBtn = createLinkButton("\u2190 Back to User Login", COLOR_TEXT_MUTED); backBtn.addActionListener(e -> cardLayout.show(mainPanel, "USER_LOGIN")); panel.add(backBtn, gbc);
        
        return panel;
    }

    private JPanel createAdminRegisterPanel() {
        JPanel panel = createWhiteCard(); GridBagConstraints gbc = createGbc();
        panel.add(createTitle("New Admin"), gbc);
        JTextField nameField = createStyledTextField(); JTextField adminIdField = createStyledTextField(); JPasswordField passwordField = createStyledPasswordField();
        
        JLabel passHint = new JLabel("Min 8 chars, combination of letters and numbers");
        passHint.setFont(new Font("Segoe UI", Font.ITALIC, 11));
        passHint.setForeground(COLOR_TEXT_MUTED);
        
        panel.add(createLabeledField("Admin Full Name", nameField), gbc); panel.add(createLabeledField("Choose Admin ID", adminIdField), gbc); panel.add(createLabeledField("Admin Password", passwordField), gbc);
        
        gbc.insets = new Insets(0, 5, 15, 5);
        panel.add(passHint, gbc);
        gbc.insets = new Insets(5, 5, 15, 5);
        
        JButton registerBtn = createPrimaryButton("Register Admin", COLOR_ADMIN);
        registerBtn.addActionListener(e -> {
            String uname = adminIdField.getText().trim();
            String pass = new String(passwordField.getPassword());
            
            if (uname.isEmpty()) {
                showError("Admin ID cannot be empty.");
                return;
            }
            if (adminCredentials.containsKey(uname)) {
                showError("Registration Failed: Admin ID already exists.");
                return;
            }
            
            // --- NEW: ADMIN PASSWORD VALIDATION & REGISTRATION ---
            if (isValidPassword(pass)) { 
                adminCredentials.put(uname, pass);
                JOptionPane.showMessageDialog(this, "Admin Registration Successful! Please login."); 
                cardLayout.show(mainPanel, "ADMIN_LOGIN"); 
            } else { 
                showError("Password must be at least 8 characters long and contain a combination of letters and numbers."); 
            }
        });
        
        setAsDefaultButton(panel, registerBtn);
        
        panel.add(registerBtn, gbc);
        JButton backBtn = createLinkButton("\u2190 Back to Admin Login", COLOR_TEXT_MUTED); backBtn.addActionListener(e -> cardLayout.show(mainPanel, "ADMIN_LOGIN")); panel.add(backBtn, gbc);
        
        return panel;
    }

    // ================= 5. USER DASHBOARD =================
    private JPanel createUserDashboardPanel() {
        JPanel dashboard = new JPanel(new BorderLayout()); dashboard.setBackground(COLOR_BG);
        JPanel header = new JPanel(new BorderLayout()); header.setBackground(COLOR_CARD); header.setBorder(BorderFactory.createCompoundBorder(new LineBorder(new Color(230, 230, 230), 1), new EmptyBorder(15, 30, 15, 30)));
        JLabel title = new JLabel("Drive & Go"); title.setForeground(COLOR_PRIMARY); title.setFont(new Font("Segoe UI", Font.BOLD, 24));

        JPanel navMenu = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 0)); navMenu.setBackground(COLOR_CARD);
        JButton rentNavBtn = createLinkButton("Rent a Vehicle", COLOR_PRIMARY); rentNavBtn.setFont(new Font("Segoe UI", Font.BOLD, 16));
        JButton myBookingsNavBtn = createLinkButton("My Bookings", COLOR_TEXT_MUTED); myBookingsNavBtn.setFont(new Font("Segoe UI", Font.BOLD, 16));
        navMenu.add(rentNavBtn); navMenu.add(myBookingsNavBtn);

        JButton logoutBtn = createPrimaryButton("Logout", COLOR_DANGER); logoutBtn.setPreferredSize(new Dimension(100, 35));
        
        // Log out resets fields and user
        logoutBtn.addActionListener(e -> { 
            currentUser = "Guest"; 
            cardLayout.show(mainPanel, "USER_LOGIN"); 
        });
        
        header.add(title, BorderLayout.WEST); header.add(navMenu, BorderLayout.CENTER); header.add(logoutBtn, BorderLayout.EAST);

        userDashboardCardLayout = new CardLayout(); userDashboardCards = new JPanel(userDashboardCardLayout);
        rentContainer = new JPanel(new BorderLayout(30, 0)); rentContainer.setBackground(COLOR_BG); rentContainer.setBorder(new EmptyBorder(30, 40, 30, 40));
        myBookingsContainer = new JPanel(new BorderLayout()); myBookingsContainer.setBackground(COLOR_BG); myBookingsContainer.setBorder(new EmptyBorder(30, 40, 30, 40));
        userDashboardCards.add(rentContainer, "RENT"); userDashboardCards.add(myBookingsContainer, "MY_BOOKINGS");

        rentNavBtn.addActionListener(e -> { rentNavBtn.setForeground(COLOR_PRIMARY); myBookingsNavBtn.setForeground(COLOR_TEXT_MUTED); refreshAvailableCarsUI(); userDashboardCardLayout.show(userDashboardCards, "RENT"); });
        myBookingsNavBtn.addActionListener(e -> { myBookingsNavBtn.setForeground(COLOR_PRIMARY); rentNavBtn.setForeground(COLOR_TEXT_MUTED); refreshMyBookingsUI(); userDashboardCardLayout.show(userDashboardCards, "MY_BOOKINGS"); });

        dashboard.add(header, BorderLayout.NORTH); dashboard.add(userDashboardCards, BorderLayout.CENTER);
        return dashboard;
    }

    private void refreshAvailableCarsUI() {
        rentContainer.removeAll();

        JPanel carsListPanel = new JPanel(); carsListPanel.setLayout(new BoxLayout(carsListPanel, BoxLayout.Y_AXIS)); carsListPanel.setBackground(COLOR_BG);
        List<JCheckBox> checkBoxes = new ArrayList<>();
        
        for (Vehicle v : masterFleet) {
            JCheckBox cb = new JCheckBox(); cb.setBackground(COLOR_CARD); cb.setCursor(new Cursor(Cursor.HAND_CURSOR));
            checkBoxes.add(cb); carsListPanel.add(createVehicleCard(v, cb)); carsListPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        }
        
        JScrollPane scrollPane = new JScrollPane(carsListPanel); scrollPane.setBorder(null); scrollPane.getViewport().setBackground(COLOR_BG); scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        // Booking Side Panel
        JPanel bookingPanel = createWhiteCard(); bookingPanel.setPreferredSize(new Dimension(340, 0)); bookingPanel.setLayout(new BoxLayout(bookingPanel, BoxLayout.Y_AXIS));
        JLabel bookTitle = new JLabel("Booking Details"); bookTitle.setFont(new Font("Segoe UI", Font.BOLD, 20)); bookTitle.setForeground(COLOR_TEXT);
        
        JLabel dateLabel = new JLabel("Select Date (Up to 6 Months):"); dateLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        SimpleDateFormat sdf = new SimpleDateFormat("EEE, MMM dd, yyyy");
        JButton datePickerBtn = new JButton("📅  " + sdf.format(userSelectedBookingDate));
        datePickerBtn.setFont(new Font("Segoe UI", Font.BOLD, 14)); datePickerBtn.setBackground(COLOR_BG); datePickerBtn.setForeground(COLOR_TEXT); datePickerBtn.setFocusPainted(false); datePickerBtn.setCursor(new Cursor(Cursor.HAND_CURSOR)); datePickerBtn.setBorder(BorderFactory.createCompoundBorder(new LineBorder(COLOR_BORDER, 1, true), new EmptyBorder(10, 15, 10, 15))); datePickerBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 45));
        
        datePickerBtn.addActionListener(e -> {
            CustomDatePicker picker = new CustomDatePicker(this, userSelectedBookingDate); picker.setVisible(true);
            Date picked = picker.getPickedDate();
            if (picked != null) { userSelectedBookingDate = picked; datePickerBtn.setText("📅  " + sdf.format(userSelectedBookingDate)); }
        });

        JRadioButton hourlyRadio = new JRadioButton("Hourly Booking"); hourlyRadio.setFont(new Font("Segoe UI", Font.BOLD, 14)); hourlyRadio.setBackground(COLOR_CARD); hourlyRadio.setSelected(true);
        JRadioButton dailyRadio = new JRadioButton("Full Day Booking"); dailyRadio.setFont(new Font("Segoe UI", Font.BOLD, 14)); dailyRadio.setBackground(COLOR_CARD);
        ButtonGroup durationGroup = new ButtonGroup(); durationGroup.add(hourlyRadio); durationGroup.add(dailyRadio);

        JLabel timeLabel = new JLabel("Start Time:"); timeLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        String[] times = new String[24]; for (int i = 0; i < 24; i++) { times[i] = formatTime(i); }
        JComboBox<String> timeBox = new JComboBox<>(times); timeBox.setSelectedIndex(9); timeBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 35)); timeBox.setFont(FONT_INPUT);

        JLabel hoursLabel = new JLabel("Number of Hours:"); hoursLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        JSpinner hoursSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 12, 1)); hoursSpinner.setMaximumSize(new Dimension(Integer.MAX_VALUE, 35)); hoursSpinner.setFont(FONT_INPUT);

        hourlyRadio.addActionListener(e -> { hoursSpinner.setEnabled(true); timeBox.setEnabled(true); });
        dailyRadio.addActionListener(e -> { hoursSpinner.setEnabled(false); timeBox.setEnabled(false); });

        JButton confirmBtn = createPrimaryButton("Confirm Booking", COLOR_SUCCESS); confirmBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));
        
        confirmBtn.addActionListener(e -> {
            String finalDateStr = new SimpleDateFormat("MMM dd, yyyy").format(userSelectedBookingDate);
            boolean isHourly = hourlyRadio.isSelected();
            int startHour = timeBox.getSelectedIndex();
            int selectedHours = (int) hoursSpinner.getValue();
            int endHour = startHour + selectedHours;

            List<Vehicle> toBook = new ArrayList<>();
            for (int i = 0; i < checkBoxes.size(); i++) {
                if (checkBoxes.get(i).isSelected()) {
                    Vehicle v = masterFleet.get(i);
                    if(isConflict(v, userSelectedBookingDate, !isHourly, startHour, endHour)) {
                        showError(v.name + " is already booked during this time slot on " + finalDateStr + ".\nPlease select a different car or time.");
                        return;
                    }
                    toBook.add(v);
                }
            }
            if (toBook.isEmpty()) { showError("Please check the box for at least one vehicle."); return; }

            String durationStr = isHourly ? formatTime(startHour) + " - " + formatTime(endHour) + " (" + selectedHours + " hrs)" : "Full Day";

            for(Vehicle v : toBook) {
                int cost = isHourly ? (v.priceHr * selectedHours) : v.priceDay;
                String bId = "#B-" + (nextBookingId++);
                Booking newBooking = new Booking(bId, currentUser, v, userSelectedBookingDate, finalDateStr, !isHourly, startHour, endHour, cost, durationStr);
                
                allBookings.add(newBooking);
                adminBookingsTableModel.addRow(new Object[]{bId, currentUser, v.name, finalDateStr, durationStr, "$" + cost + ".00"});
                
                totalRevenueAmt += cost; currentlyBookedAmt++;
            }
            
            refreshAdminInventoryTable(adminSelectedDate);
            
            adminTotalRevenueLabel.setText("$" + String.format("%,d", totalRevenueAmt) + ".00");
            adminCurrentlyBookedLabel.setText(String.valueOf(currentlyBookedAmt));
            
            for(JCheckBox cb : checkBoxes) cb.setSelected(false);
            JOptionPane.showMessageDialog(this, "Success! Booked for " + finalDateStr + "\nSlot: " + durationStr, "Booking Confirmed", JOptionPane.INFORMATION_MESSAGE);
        });

        bookingPanel.add(bookTitle); bookingPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        bookingPanel.add(dateLabel); bookingPanel.add(Box.createRigidArea(new Dimension(0, 5))); bookingPanel.add(datePickerBtn); bookingPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        bookingPanel.add(hourlyRadio); bookingPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        bookingPanel.add(timeLabel); bookingPanel.add(Box.createRigidArea(new Dimension(0, 2))); bookingPanel.add(timeBox); bookingPanel.add(Box.createRigidArea(new Dimension(0, 10)));
        bookingPanel.add(hoursLabel); bookingPanel.add(Box.createRigidArea(new Dimension(0, 2))); bookingPanel.add(hoursSpinner); bookingPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        bookingPanel.add(dailyRadio); bookingPanel.add(Box.createVerticalGlue()); bookingPanel.add(confirmBtn);

        rentContainer.add(scrollPane, BorderLayout.CENTER); rentContainer.add(bookingPanel, BorderLayout.EAST);
        rentContainer.revalidate(); rentContainer.repaint();
    }

    private void refreshMyBookingsUI() {
        myBookingsContainer.removeAll();
        JLabel title = new JLabel("My Reserved Vehicles"); title.setFont(FONT_TITLE); title.setForeground(COLOR_TEXT); title.setBorder(new EmptyBorder(0,0,20,0));
        myBookingsContainer.add(title, BorderLayout.NORTH);

        JPanel listPanel = new JPanel(); listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS)); listPanel.setBackground(COLOR_BG);

        boolean hasBookings = false;
        for (Booking b : allBookings) { 
            if(b.bookedBy.equals(currentUser)) {
                listPanel.add(createBookingCard(b)); listPanel.add(Box.createRigidArea(new Dimension(0, 15)));
                hasBookings = true;
            }
        }
        
        if (!hasBookings) {
            JLabel empty = new JLabel("You have no upcoming bookings."); empty.setFont(FONT_SUBTITLE); listPanel.add(empty);
        }

        JScrollPane scrollPane = new JScrollPane(listPanel); scrollPane.setBorder(null); scrollPane.getViewport().setBackground(COLOR_BG); scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        myBookingsContainer.add(scrollPane, BorderLayout.CENTER); myBookingsContainer.revalidate(); myBookingsContainer.repaint();
    }

    private JPanel createVehicleCard(Vehicle v, JCheckBox cb) {
        JPanel card = new JPanel(new BorderLayout(15, 0)); card.setBackground(COLOR_CARD); card.setBorder(BorderFactory.createCompoundBorder(new LineBorder(COLOR_BORDER, 1, true), new EmptyBorder(15, 15, 15, 20)));
        card.setCursor(new Cursor(Cursor.HAND_CURSOR)); card.addMouseListener(new MouseAdapter() { public void mouseClicked(MouseEvent e) { cb.setSelected(!cb.isSelected()); }});

        JPanel leftPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 0)); leftPanel.setBackground(COLOR_CARD); leftPanel.add(cb);
        JLabel imageLabel = new JLabel("Loading..."); imageLabel.setPreferredSize(new Dimension(160, 100)); imageLabel.setHorizontalAlignment(SwingConstants.CENTER); imageLabel.setBorder(new LineBorder(new Color(230,230,230)));
        loadImageAsync(v.imageUrl, imageLabel, 160, 100); leftPanel.add(imageLabel);

        JPanel textPanel = new JPanel(); textPanel.setLayout(new BoxLayout(textPanel, BoxLayout.Y_AXIS)); textPanel.setBackground(COLOR_CARD);
        JLabel nameLabel = new JLabel(v.name); nameLabel.setFont(new Font("Segoe UI", Font.BOLD, 18));
        JLabel catLabel = new JLabel(v.category); catLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13)); catLabel.setForeground(COLOR_TEXT_MUTED);
        textPanel.add(nameLabel); textPanel.add(Box.createRigidArea(new Dimension(0, 4))); textPanel.add(catLabel); leftPanel.add(textPanel);

        JPanel pricePanel = new JPanel(); pricePanel.setLayout(new BoxLayout(pricePanel, BoxLayout.Y_AXIS)); pricePanel.setBackground(COLOR_CARD);
        JLabel hourLabel = new JLabel("$" + v.priceHr + " / hr"); hourLabel.setFont(new Font("Segoe UI", Font.BOLD, 16)); hourLabel.setForeground(COLOR_PRIMARY); hourLabel.setAlignmentX(Component.RIGHT_ALIGNMENT);
        JLabel dayLabel = new JLabel("$" + v.priceDay + " / day"); dayLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13)); dayLabel.setForeground(COLOR_TEXT_MUTED); dayLabel.setAlignmentX(Component.RIGHT_ALIGNMENT);
        pricePanel.add(hourLabel); pricePanel.add(Box.createRigidArea(new Dimension(0, 4))); pricePanel.add(dayLabel);

        card.add(leftPanel, BorderLayout.WEST); card.add(pricePanel, BorderLayout.EAST); return card;
    }

    private JPanel createBookingCard(Booking b) {
        JPanel card = new JPanel(new BorderLayout(15, 0)); card.setBackground(COLOR_CARD); card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 5, 0, 0, COLOR_SUCCESS), BorderFactory.createCompoundBorder(new LineBorder(COLOR_BORDER, 1), new EmptyBorder(15, 15, 15, 20))));

        JPanel leftPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 0)); leftPanel.setBackground(COLOR_CARD);
        JLabel imageLabel = new JLabel(); imageLabel.setPreferredSize(new Dimension(120, 80)); imageLabel.setBorder(new LineBorder(new Color(230,230,230)));
        loadImageAsync(b.vehicle.imageUrl, imageLabel, 120, 80); leftPanel.add(imageLabel);

        JPanel textPanel = new JPanel(new GridLayout(3, 1)); textPanel.setBackground(COLOR_CARD);
        JLabel nameLabel = new JLabel(b.vehicle.name); nameLabel.setFont(new Font("Segoe UI", Font.BOLD, 18));
        JLabel dateLabel = new JLabel(b.dateStr); dateLabel.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        JLabel durLabel = new JLabel(b.durationStr); durLabel.setFont(new Font("Segoe UI", Font.BOLD, 13)); durLabel.setForeground(COLOR_PRIMARY);
        textPanel.add(nameLabel); textPanel.add(dateLabel); textPanel.add(durLabel); leftPanel.add(textPanel);

        JPanel rightPanel = new JPanel(); rightPanel.setLayout(new BoxLayout(rightPanel, BoxLayout.Y_AXIS)); rightPanel.setBackground(COLOR_CARD);
        
        JLabel totalLabel = new JLabel("Total: $" + b.totalCost); totalLabel.setFont(new Font("Segoe UI", Font.BOLD, 18)); totalLabel.setAlignmentX(Component.RIGHT_ALIGNMENT);
        
        JButton cancelBtn = createPrimaryButton("Cancel Booking", COLOR_DANGER);
        cancelBtn.setPreferredSize(new Dimension(140, 35));
        cancelBtn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        cancelBtn.setAlignmentX(Component.RIGHT_ALIGNMENT);
        
        cancelBtn.addActionListener(e -> {
            int opt = JOptionPane.showConfirmDialog(this, "Cancel booking for " + b.vehicle.name + "?", "Confirm Cancel", JOptionPane.YES_NO_OPTION);
            if(opt == JOptionPane.YES_OPTION) {
                allBookings.remove(b);
                totalRevenueAmt -= b.totalCost;
                currentlyBookedAmt--;
                
                for(int i=0; i<adminBookingsTableModel.getRowCount(); i++) {
                    if(adminBookingsTableModel.getValueAt(i, 0).equals(b.bookingId)) {
                        adminBookingsTableModel.removeRow(i); break;
                    }
                }
                
                refreshAdminInventoryTable(adminSelectedDate);
                
                adminTotalRevenueLabel.setText("$" + String.format("%,d", totalRevenueAmt) + ".00");
                adminCurrentlyBookedLabel.setText(String.valueOf(currentlyBookedAmt));
                
                refreshMyBookingsUI();
                JOptionPane.showMessageDialog(this, "Booking Cancelled. The vehicle is now free for that time slot.");
            }
        });

        rightPanel.add(totalLabel); rightPanel.add(Box.createRigidArea(new Dimension(0, 10))); rightPanel.add(cancelBtn);
        card.add(leftPanel, BorderLayout.WEST); card.add(rightPanel, BorderLayout.EAST); return card;
    }

    // ================= HELPER LOGIC =================
    private boolean isConflict(Vehicle v, Date date, boolean fullDay, int sHour, int eHour) {
        for(Booking b : allBookings) {
            if(b.vehicle.id.equals(v.id) && isSameDay(b.dateObj, date)) {
                if(b.isFullDay || fullDay) return true;
                if(sHour < b.endHour && eHour > b.startHour) return true;
            }
        }
        return false;
    }

    private boolean isSameDay(Date d1, Date d2) {
        Calendar cal1 = Calendar.getInstance(); cal1.setTime(d1);
        Calendar cal2 = Calendar.getInstance(); cal2.setTime(d2);
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) && cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR);
    }

    private String formatTime(int hour24) {
        int h = hour24 % 24;
        String ampm = (hour24 % 24) < 12 ? "AM" : "PM";
        int hr12 = h % 12 == 0 ? 12 : h % 12;
        return String.format("%02d:00 %s", hr12, ampm);
    }

    // ================= CUSTOM CALENDAR DATE PICKER =================
    class CustomDatePicker extends JDialog {
        private Date pickedDate = null;
        private Calendar currentViewCal, todayCal, maxCal;
        private JLabel monthYearLabel;
        private JPanel daysPanel;
        
        public CustomDatePicker(JFrame parent, Date initialDate) {
            super(parent, "Select a Date", true);
            setSize(320, 360); setLocationRelativeTo(parent); setResizable(false);
            getContentPane().setBackground(COLOR_CARD); setLayout(new BorderLayout());

            todayCal = Calendar.getInstance(); zeroTime(todayCal);
            maxCal = Calendar.getInstance(); zeroTime(maxCal);
            maxCal.add(Calendar.MONTH, 6); 

            currentViewCal = Calendar.getInstance();
            if(initialDate != null) currentViewCal.setTime(initialDate);
            zeroTime(currentViewCal); currentViewCal.set(Calendar.DAY_OF_MONTH, 1);

            JPanel header = new JPanel(new BorderLayout()); header.setBackground(COLOR_PRIMARY); header.setBorder(new EmptyBorder(10, 10, 10, 10));
            JButton prevBtn = createNavButton("<"); JButton nextBtn = createNavButton(">");
            monthYearLabel = new JLabel("", SwingConstants.CENTER); monthYearLabel.setFont(new Font("Segoe UI", Font.BOLD, 16)); monthYearLabel.setForeground(Color.WHITE);

            prevBtn.addActionListener(e -> { currentViewCal.add(Calendar.MONTH, -1); updateCalendar(); });
            nextBtn.addActionListener(e -> { currentViewCal.add(Calendar.MONTH, 1); updateCalendar(); });

            header.add(prevBtn, BorderLayout.WEST); header.add(monthYearLabel, BorderLayout.CENTER); header.add(nextBtn, BorderLayout.EAST);
            daysPanel = new JPanel(new GridLayout(0, 7, 2, 2)); daysPanel.setBackground(COLOR_CARD); daysPanel.setBorder(new EmptyBorder(10, 10, 10, 10));

            add(header, BorderLayout.NORTH); add(daysPanel, BorderLayout.CENTER);
            updateCalendar(); 
        }

        public Date getPickedDate() { return pickedDate; }

        private void updateCalendar() {
            daysPanel.removeAll();
            monthYearLabel.setText(new SimpleDateFormat("MMMM yyyy").format(currentViewCal.getTime()));
            String[] headers = {"Su", "Mo", "Tu", "We", "Th", "Fr", "Sa"};
            for (String h : headers) {
                JLabel lbl = new JLabel(h, SwingConstants.CENTER); lbl.setFont(new Font("Segoe UI", Font.BOLD, 12)); lbl.setForeground(COLOR_TEXT_MUTED); daysPanel.add(lbl);
            }
            int firstDayOfWeek = currentViewCal.get(Calendar.DAY_OF_WEEK);
            int daysInMonth = currentViewCal.getActualMaximum(Calendar.DAY_OF_MONTH);
            for (int i = 1; i < firstDayOfWeek; i++) { daysPanel.add(new JLabel("")); }

            Calendar iterCal = (Calendar) currentViewCal.clone();
            for (int day = 1; day <= daysInMonth; day++) {
                iterCal.set(Calendar.DAY_OF_MONTH, day); long time = iterCal.getTimeInMillis();
                JButton dayBtn = new JButton(String.valueOf(day)); dayBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14)); dayBtn.setBackground(COLOR_CARD); dayBtn.setBorder(BorderFactory.createEmptyBorder()); dayBtn.setFocusPainted(false);
                if (time < todayCal.getTimeInMillis() || time > maxCal.getTimeInMillis()) {
                    dayBtn.setEnabled(false); dayBtn.setForeground(new Color(210, 210, 210));
                } else {
                    dayBtn.setForeground(COLOR_TEXT); dayBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
                    dayBtn.addMouseListener(new MouseAdapter() {
                        public void mouseEntered(MouseEvent e) { dayBtn.setBackground(COLOR_BG); }
                        public void mouseExited(MouseEvent e) { dayBtn.setBackground(COLOR_CARD); }
                    });
                    Date dayDate = iterCal.getTime();
                    dayBtn.addActionListener(e -> { pickedDate = dayDate; dispose(); });
                }
                daysPanel.add(dayBtn);
            }
            daysPanel.revalidate(); daysPanel.repaint();
        }
        private void zeroTime(Calendar c) { c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0); }
        private JButton createNavButton(String text) { JButton b = new JButton(text); b.setFont(new Font("Segoe UI", Font.BOLD, 16)); b.setForeground(Color.WHITE); b.setBackground(COLOR_PRIMARY); b.setBorder(BorderFactory.createEmptyBorder(5, 15, 5, 15)); b.setFocusPainted(false); b.setCursor(new Cursor(Cursor.HAND_CURSOR)); return b; }
    }

    private void loadImageAsync(String urlString, JLabel label, int width, int height) {
        SwingWorker<ImageIcon, Void> worker = new SwingWorker<ImageIcon, Void>() {
            protected ImageIcon doInBackground() throws Exception {
                URL url = new URL(urlString); Image img = ImageIO.read(url);
                if (img != null) { return new ImageIcon(img.getScaledInstance(width, height, Image.SCALE_SMOOTH)); } return null;
            }
            protected void done() {
                try {
                    ImageIcon icon = get();
                    if (icon != null) { label.setText(""); label.setIcon(icon); } 
                    else { label.setText("No Image"); }
                } catch (Exception e) { label.setText("Image Error"); }
            }
        }; worker.execute();
    }

    // ================= 6. ADMIN DASHBOARD =================
    private JPanel createAdminDashboardPanel() {
        JPanel dashboard = new JPanel(new BorderLayout()); dashboard.setBackground(COLOR_BG);
        JPanel header = new JPanel(new BorderLayout()); header.setBackground(COLOR_CARD); header.setBorder(BorderFactory.createCompoundBorder(new LineBorder(new Color(230, 230, 230), 1), new EmptyBorder(20, 30, 20, 30)));
        JLabel title = new JLabel("Operations Dashboard"); title.setForeground(COLOR_ADMIN); title.setFont(new Font("Segoe UI", Font.BOLD, 24));
        JButton logoutBtn = createPrimaryButton("Logout", COLOR_DANGER); logoutBtn.setPreferredSize(new Dimension(100, 40)); 
        
        logoutBtn.addActionListener(e -> {
            cardLayout.show(mainPanel, "USER_LOGIN");
        });
        
        header.add(title, BorderLayout.WEST); header.add(logoutBtn, BorderLayout.EAST);
        
        JPanel content = new JPanel(); content.setBackground(COLOR_BG); content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS)); content.setBorder(new EmptyBorder(30, 40, 30, 40));

        JPanel statsPanel = new JPanel(new GridLayout(1, 3, 25, 0)); statsPanel.setBackground(COLOR_BG); statsPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
        statsPanel.add(createStatCard("Total Fleet Cars", String.valueOf(masterFleet.size()), COLOR_PRIMARY, null));
        adminCurrentlyBookedLabel = new JLabel(String.valueOf(currentlyBookedAmt)); statsPanel.add(createStatCard("Total Bookings", "", COLOR_DANGER, adminCurrentlyBookedLabel));
        adminTotalRevenueLabel = new JLabel("$" + String.format("%,d", totalRevenueAmt) + ".00"); statsPanel.add(createStatCard("Total Revenue", "", COLOR_SUCCESS, adminTotalRevenueLabel));
        
        content.add(statsPanel); content.add(Box.createRigidArea(new Dimension(0, 30)));
        
        // Active Bookings Table
        content.add(createLiveTableSection("Live Active Bookings", adminBookingsTableModel)); 
        content.add(Box.createRigidArea(new Dimension(0, 30)));
        
        // Admin Daily Inventory Schedule
        JPanel invSection = new JPanel(new BorderLayout());
        invSection.setBackground(COLOR_CARD);
        invSection.setBorder(BorderFactory.createCompoundBorder(new LineBorder(new Color(230,230,230)), new EmptyBorder(20,20,20,20)));
        
        JPanel invHeader = new JPanel(new BorderLayout());
        invHeader.setOpaque(false);
        JLabel invTitle = new JLabel("Daily Inventory Schedule");
        invTitle.setFont(new Font("Segoe UI", Font.BOLD, 18));
        
        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy");
        JButton datePickerBtn = new JButton("📅  " + sdf.format(adminSelectedDate));
        datePickerBtn.setFont(new Font("Segoe UI", Font.BOLD, 13));
        datePickerBtn.setBackground(COLOR_BG);
        datePickerBtn.setForeground(COLOR_TEXT);
        datePickerBtn.setFocusPainted(false);
        datePickerBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        datePickerBtn.setBorder(BorderFactory.createCompoundBorder(new LineBorder(COLOR_BORDER, 1, true), new EmptyBorder(6, 12, 6, 12)));
        
        datePickerBtn.addActionListener(e -> {
             CustomDatePicker picker = new CustomDatePicker(this, adminSelectedDate);
             picker.setVisible(true);
             if (picker.getPickedDate() != null) {
                 adminSelectedDate = picker.getPickedDate();
                 datePickerBtn.setText("📅  " + sdf.format(adminSelectedDate));
                 refreshAdminInventoryTable(adminSelectedDate);
             }
        });

        adminDailySummaryLabel = new JLabel("Available: -  |  Booked: -");
        adminDailySummaryLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));
        adminDailySummaryLabel.setForeground(COLOR_TEXT_MUTED);

        JPanel rightHeader = new JPanel(new FlowLayout(FlowLayout.RIGHT, 15, 0));
        rightHeader.setOpaque(false);
        rightHeader.add(adminDailySummaryLabel);
        rightHeader.add(datePickerBtn);

        invHeader.add(invTitle, BorderLayout.WEST);
        invHeader.add(rightHeader, BorderLayout.EAST);
        invHeader.setBorder(new EmptyBorder(0, 0, 15, 0));
        
        JTable invTable = new JTable(adminInventoryTableModel);
        invTable.setRowHeight(40); invTable.setShowVerticalLines(false); invTable.setGridColor(new Color(240,240,240)); invTable.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        JTableHeader header2 = invTable.getTableHeader(); header2.setBackground(new Color(248,249,250)); header2.setPreferredSize(new Dimension(0,40)); ((DefaultTableCellRenderer)header2.getDefaultRenderer()).setHorizontalAlignment(JLabel.LEFT);
        
        invSection.add(invHeader, BorderLayout.NORTH);
        invSection.add(new JScrollPane(invTable), BorderLayout.CENTER);
        
        refreshAdminInventoryTable(adminSelectedDate); 
        content.add(invSection);

        dashboard.add(header, BorderLayout.NORTH);
        JScrollPane scrollPane = new JScrollPane(content); scrollPane.setBorder(null); dashboard.add(scrollPane, BorderLayout.CENTER);
        return dashboard;
    }

    // ================= UI UTILITY METHODS =================
    private void setAsDefaultButton(JPanel panel, JButton button) {
        panel.addAncestorListener(new AncestorListener() {
            @Override
            public void ancestorAdded(AncestorEvent event) {
                JRootPane root = SwingUtilities.getRootPane(panel);
                if (root != null) root.setDefaultButton(button);
            }
            @Override
            public void ancestorRemoved(AncestorEvent event) {
                JRootPane root = SwingUtilities.getRootPane(panel);
                if (root != null && root.getDefaultButton() == button) root.setDefaultButton(null);
            }
            @Override
            public void ancestorMoved(AncestorEvent event) {}
        });
    }

    private JPanel createWhiteCard() { JPanel panel = new JPanel(new GridBagLayout()); panel.setBackground(COLOR_CARD); panel.setBorder(BorderFactory.createCompoundBorder(new LineBorder(new Color(220, 220, 220), 1, true), new EmptyBorder(40, 40, 40, 40))); return panel; }
    private JLabel createTitle(String text) { JLabel label = new JLabel(text, SwingConstants.CENTER); label.setFont(FONT_TITLE); label.setForeground(COLOR_TEXT); return label; }
    private JLabel createSubtitle(String text) { JLabel label = new JLabel(text, SwingConstants.CENTER); label.setFont(FONT_SUBTITLE); label.setForeground(COLOR_TEXT_MUTED); return label; }
    private JPanel createLabeledField(String labelText, JComponent field) { JPanel panel = new JPanel(new BorderLayout()); panel.setOpaque(false); JLabel label = new JLabel(labelText); label.setFont(FONT_LABEL); label.setForeground(COLOR_TEXT); label.setBorder(new EmptyBorder(0, 0, 5, 0)); panel.add(label, BorderLayout.NORTH); panel.add(field, BorderLayout.CENTER); return panel; }
    private JTextField createStyledTextField() { JTextField field = new JTextField(20); field.setFont(FONT_INPUT); field.setBorder(BorderFactory.createCompoundBorder(new LineBorder(COLOR_BORDER, 1, true), new EmptyBorder(10, 10, 10, 10))); return field; }
    private JPasswordField createStyledPasswordField() { JPasswordField field = new JPasswordField(20); field.setFont(FONT_INPUT); field.setBorder(BorderFactory.createCompoundBorder(new LineBorder(COLOR_BORDER, 1, true), new EmptyBorder(10, 10, 10, 10))); return field; }
    
    private JButton createPrimaryButton(String text, Color bgColor) {
        JButton btn = new JButton(text); btn.setFont(new Font("Segoe UI", Font.BOLD, 15)); btn.setBackground(bgColor); btn.setForeground(Color.WHITE); btn.setFocusPainted(false); btn.setBorderPainted(false); btn.setCursor(new Cursor(Cursor.HAND_CURSOR)); btn.setPreferredSize(new Dimension(0, 45)); 
        btn.addMouseListener(new MouseAdapter() { public void mouseEntered(MouseEvent e) { btn.setBackground(bgColor.darker()); } public void mouseExited(MouseEvent e) { btn.setBackground(bgColor); }}); return btn;
    }
    private JButton createLinkButton(String text, Color color) { JButton btn = new JButton(text); btn.setFont(new Font("Segoe UI", Font.PLAIN, 13)); btn.setForeground(color); btn.setContentAreaFilled(false); btn.setBorderPainted(false); btn.setFocusPainted(false); btn.setCursor(new Cursor(Cursor.HAND_CURSOR)); return btn; }
    private GridBagConstraints createGbc() { GridBagConstraints gbc = new GridBagConstraints(); gbc.gridx = 0; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.insets = new Insets(5, 5, 15, 5); return gbc; }
    
    // --- NEW: PASSWORD VALIDATION LOGIC ---
    private boolean isValidPassword(String password) { 
        // Requires at least one letter, at least one number, and minimum 8 characters total
        return Pattern.compile("^(?=.*[a-zA-Z])(?=.*[0-9]).{8,}$").matcher(password).matches(); 
    }
    
    private void showError(String msg) { JOptionPane.showMessageDialog(this, msg, "Authentication Error", JOptionPane.ERROR_MESSAGE); }

    private JPanel createStatCard(String title, String defaultVal, Color accent, JLabel dynamicLabel) {
        JPanel c = new JPanel(new BorderLayout()); c.setBackground(COLOR_CARD); c.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0,5,0,0,accent), BorderFactory.createCompoundBorder(new LineBorder(new Color(230,230,230)), new EmptyBorder(20,25,20,25))));
        JLabel t = new JLabel(title.toUpperCase()); t.setForeground(COLOR_TEXT_MUTED); t.setFont(new Font("Segoe UI", Font.BOLD, 12));
        JLabel v = dynamicLabel != null ? dynamicLabel : new JLabel(defaultVal); v.setFont(new Font("Segoe UI", Font.BOLD, 32)); v.setBorder(new EmptyBorder(10,0,0,0));
        c.add(t, BorderLayout.NORTH); c.add(v, BorderLayout.CENTER); return c;
    }

    private JPanel createLiveTableSection(String title, DefaultTableModel model) {
        JPanel p = new JPanel(new BorderLayout()); p.setBackground(COLOR_CARD); p.setBorder(BorderFactory.createCompoundBorder(new LineBorder(new Color(230,230,230)), new EmptyBorder(20,20,20,20)));
        JLabel l = new JLabel(title); l.setFont(new Font("Segoe UI", Font.BOLD, 18)); l.setBorder(new EmptyBorder(0,0,15,0)); p.add(l, BorderLayout.NORTH);
        JTable t = new JTable(model); t.setRowHeight(40); t.setShowVerticalLines(false); t.setGridColor(new Color(240,240,240)); t.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        JTableHeader header = t.getTableHeader(); header.setBackground(new Color(248,249,250)); header.setPreferredSize(new Dimension(0,40)); ((DefaultTableCellRenderer)header.getDefaultRenderer()).setHorizontalAlignment(JLabel.LEFT);
        p.add(new JScrollPane(t), BorderLayout.CENTER); return p;
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new VehicleRentalApp().setVisible(true));
    }
}