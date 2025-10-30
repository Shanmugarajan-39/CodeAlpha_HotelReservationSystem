import java.io.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Hotel Reservation System (single-file Java)
 * Features:
 * - Room categories (Standard, Deluxe, Suite)
 * - Search rooms by category and date range
 * - Make and cancel reservations
 * - Payment simulation
 * - View booking details
 * - Persistence using Java serialization to hotel_data.ser
 *
 * How to run:
 * 1. Save this file as HotelReservationSystem.java
 * 2. Compile: javac HotelReservationSystem.java
 * 3. Run: java HotelReservationSystem
 *
 * Dates: use YYYY-MM-DD format
 */
public class HotelReservationSystem {

    // -------------------- Models --------------------
    static class Room implements Serializable {
        private static final long serialVersionUID = 1L;
        int roomId;
        String category;
        double pricePerNight;

        Room(int roomId, String category, double pricePerNight) {
            this.roomId = roomId;
            this.category = category;
            this.pricePerNight = pricePerNight;
        }

        @Override
        public String toString() {
            return String.format("Room %d - %s - ₹%.2f/night", roomId, category, pricePerNight);
        }
    }

    static class Reservation implements Serializable {
        private static final long serialVersionUID = 1L;
        String bookingId;
        int roomId;
        String guestName;
        LocalDate checkIn;
        LocalDate checkOut;
        double totalAmount;
        boolean paid;
        LocalDate createdAt;

        Reservation(String bookingId, int roomId, String guestName, LocalDate checkIn, LocalDate checkOut, double totalAmount, boolean paid) {
            this.bookingId = bookingId;
            this.roomId = roomId;
            this.guestName = guestName;
            this.checkIn = checkIn;
            this.checkOut = checkOut;
            this.totalAmount = totalAmount;
            this.paid = paid;
            this.createdAt = LocalDate.now();
        }

        @Override
        public String toString() {
            return String.format(
                "Booking ID: %s\nGuest: %s\nRoom: %d\nCheck-in: %s\nCheck-out: %s\nTotal: ₹%.2f\nPaid: %s\nCreated: %s\n",
                bookingId, guestName, roomId, checkIn, checkOut, totalAmount, paid, createdAt
            );
        }
    }

    // -------------------- Payment Simulator --------------------
    static class PaymentSimulator {
        static boolean processPayment(double amount) {
            System.out.printf("Processing payment of ₹%.2f...\n", amount);
            // Simulate success always (could be expanded)
            System.out.println("Payment successful.");
            return true;
        }
    }

    // -------------------- Hotel (persistence + operations) --------------------
    static class Hotel implements Serializable {
        private static final long serialVersionUID = 1L;
        List<Room> rooms = new ArrayList<>();
        List<Reservation> reservations = new ArrayList<>();

        transient final static String DATA_FILE = "hotel_data.ser";

        Hotel() {
            // try load, else seed
            if (!load()) seedRooms();
        }

        void seedRooms() {
            rooms.add(new Room(101, "Standard", 1500.0));
            rooms.add(new Room(102, "Standard", 1500.0));
            rooms.add(new Room(201, "Deluxe", 2500.0));
            rooms.add(new Room(202, "Deluxe", 2700.0));
            rooms.add(new Room(301, "Suite", 4500.0));
            save();
        }

        boolean datesOverlap(LocalDate aStart, LocalDate aEnd, LocalDate bStart, LocalDate bEnd) {
            return !(aEnd.isBefore(bStart) || aEnd.equals(bStart) || bEnd.isBefore(aStart) || bEnd.equals(aStart));
        }

        List<Room> availableRooms(String category, LocalDate checkIn, LocalDate checkOut) {
            List<Room> candidates = new ArrayList<>();
            for (Room r : rooms) if (r.category.equalsIgnoreCase(category)) candidates.add(r);
            List<Room> available = new ArrayList<>();
            for (Room room : candidates) {
                boolean taken = false;
                for (Reservation res : reservations) {
                    if (res.roomId == room.roomId) {
                        if (datesOverlap(checkIn, checkOut, res.checkIn, res.checkOut)) { taken = true; break; }
                    }
                }
                if (!taken) available.add(room);
            }
            return available;
        }

        List<Room> search(String category, LocalDate checkIn, LocalDate checkOut) {
            if (!checkOut.isAfter(checkIn)) throw new IllegalArgumentException("Check-out must be after check-in");
            return availableRooms(category, checkIn, checkOut);
        }

        Reservation book(int roomId, String guestName, LocalDate checkIn, LocalDate checkOut) {
            Room room = null;
            for (Room r : rooms) if (r.roomId == roomId) { room = r; break; }
            if (room == null) throw new IllegalArgumentException("Room not found");
            for (Reservation res : reservations) {
                if (res.roomId == roomId && datesOverlap(checkIn, checkOut, res.checkIn, res.checkOut))
                    throw new IllegalArgumentException("Room not available for selected dates");
            }
            long nights = java.time.temporal.ChronoUnit.DAYS.between(checkIn, checkOut);
            double total = nights * room.pricePerNight;
            boolean paid = PaymentSimulator.processPayment(total);
            String bookingId = UUID.randomUUID().toString().substring(0, 8);
            Reservation reservation = new Reservation(bookingId, roomId, guestName, checkIn, checkOut, total, paid);
            reservations.add(reservation);
            save();
            return reservation;
        }

        double cancel(String bookingId) {
            Reservation found = null;
            for (Reservation r : reservations) if (r.bookingId.equals(bookingId)) { found = r; break; }
            if (found == null) throw new IllegalArgumentException("Booking not found");
            reservations.remove(found);
            LocalDate now = LocalDate.now();
            long daysBefore = java.time.temporal.ChronoUnit.DAYS.between(now, found.checkIn);
            double refund = 0.0;
            if (daysBefore >= 1) { refund = found.totalAmount; System.out.printf("Full refund of ₹%.2f processed.\n", refund); }
            else { System.out.println("No refund (cancellation within 24 hours of check-in)"); }
            save();
            return refund;
        }

        List<Reservation> listBookings(String guestName) {
            if (guestName == null || guestName.isEmpty()) return new ArrayList<>(reservations);
            List<Reservation> out = new ArrayList<>();
            for (Reservation r : reservations) if (r.guestName.equalsIgnoreCase(guestName)) out.add(r);
            return out;
        }

        Reservation getBooking(String bookingId) {
            for (Reservation r : reservations) if (r.bookingId.equals(bookingId)) return r;
            return null;
        }

        // Persistence
        boolean save() {
            try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(DATA_FILE))) {
                oos.writeObject(this);
                return true;
            } catch (IOException e) {
                System.err.println("Save failed: " + e.getMessage());
                return false;
            }
        }

        boolean load() {
            File f = new File(DATA_FILE);
            if (!f.exists()) return false;
            try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(f))) {
                Hotel loaded = (Hotel) ois.readObject();
                this.rooms = loaded.rooms;
                this.reservations = loaded.reservations;
                return true;
            } catch (IOException | ClassNotFoundException e) {
                System.err.println("Load failed: " + e.getMessage());
                return false;
            }
        }
    }

    // -------------------- CLI --------------------
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        DateTimeFormatter fmt = DateTimeFormatter.ISO_LOCAL_DATE;
        Hotel hotel = new Hotel();

        while (true) {
            System.out.println("\n--- Hotel Reservation System ---");
            System.out.println("1. Search rooms");
            System.out.println("2. Make reservation");
            System.out.println("3. Cancel reservation");
            System.out.println("4. View my bookings");
            System.out.println("5. View booking details");
            System.out.println("6. List all bookings (admin)");
            System.out.println("7. Exit");
            System.out.print("Choose: ");
            String choice = scanner.nextLine().trim();
            try {
                switch (choice) {
                    case "1": {
                        System.out.print("Category (Standard/Deluxe/Suite): ");
                        String cat = scanner.nextLine().trim();
                        System.out.print("Check-in (YYYY-MM-DD): ");
                        LocalDate ci = LocalDate.parse(scanner.nextLine().trim(), fmt);
                        System.out.print("Check-out (YYYY-MM-DD): ");
                        LocalDate co = LocalDate.parse(scanner.nextLine().trim(), fmt);
                        List<Room> avail = hotel.search(cat, ci, co);
                        if (avail.isEmpty()) System.out.println("No rooms available for those dates.");
                        else { System.out.println("Available rooms:"); for (Room r : avail) System.out.println(r); }
                        break;
                    }
                    case "2": {
                        System.out.print("Room ID to book: ");
                        int roomId = Integer.parseInt(scanner.nextLine().trim());
                        System.out.print("Guest name: ");
                        String name = scanner.nextLine().trim();
                        System.out.print("Check-in (YYYY-MM-DD): ");
                        LocalDate ci = LocalDate.parse(scanner.nextLine().trim(), fmt);
                        System.out.print("Check-out (YYYY-MM-DD): ");
                        LocalDate co = LocalDate.parse(scanner.nextLine().trim(), fmt);
                        Reservation res = hotel.book(roomId, name, ci, co);
                        System.out.println("Reservation successful!");
                        System.out.println(res);
                        break;
                    }
                    case "3": {
                        System.out.print("Booking ID to cancel: ");
                        String bid = scanner.nextLine().trim();
                        double refund = hotel.cancel(bid);
                        System.out.printf("Cancellation processed. Refund: ₹%.2f\n", refund);
                        break;
                    }
                    case "4": {
                        System.out.print("Enter your name to view bookings: ");
                        String name = scanner.nextLine().trim();
                        List<Reservation> lst = hotel.listBookings(name);
                        if (lst.isEmpty()) System.out.println("No bookings found.");
                        else for (Reservation r : lst) System.out.println(r);
                        break;
                    }
                    case "5": {
                        System.out.print("Booking ID: ");
                        String bid = scanner.nextLine().trim();
                        Reservation r = hotel.getBooking(bid);
                        if (r == null) System.out.println("Booking not found"); else System.out.println(r);
                        break;
                    }
                    case "6": {
                        List<Reservation> all = hotel.listBookings(null);
                        if (all.isEmpty()) System.out.println("No bookings."); else for (Reservation r : all) System.out.println(r);
                        break;
                    }
                    case "7": {
                        System.out.println("Goodbye!");
                        scanner.close();
                        return;
                    }
                    default: System.out.println("Invalid choice");
                }
            } catch (Exception e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }
}
