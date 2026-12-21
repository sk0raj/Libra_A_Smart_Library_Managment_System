# Libra – Library Management System

Libra is a Java-based library management system with student and administrator workflows. It provides a catalogue and circulation system for managing books, physical copies, borrowing requests, loans, reservations, fines, notifications, and library reports.

## Features

### Student
- Register and log in to a student account.
- Search and browse the book catalogue.
- Submit and cancel borrowing requests.
- View borrowing requests and loan history.
- Reserve books and manage reservations.
- View recommendations based on borrowing activity.
- Receive library notifications and reminders.

### Administrator
- View the library dashboard.
- Add books and additional copies, and manage copy status.
- Review, approve, or reject borrowing requests.
- Issue and return books, and manage active loans.
- Manage student accounts.
- Review and manage fines.
- View reports, including popular books and loans by category.
- Export library data to CSV.
- Create data backups.

### System
- Role-based access control for student and administrator operations.
- Password hashing and login protection.
- Validation and custom exception handling.
- Audit logging.
- Background reminder scanning.
- Demo data is seeded automatically when the data store is empty.

## Requirements

- Java 21 or later
- A desktop environment for GUI mode

## Getting Started

1. Download or clone this project.
2. Open a terminal in the directory containing `Libra.jar`.
3. Check that Java is installed:

   ```bash
   java -version
   ```

4. Start Libra:

   ```bash
   java -jar Libra.jar
   ```

The application selects its GUI or console interface based on the launch environment. You can explicitly choose an interface with the options below.

### Launch options

| Command | Description |
|---|---|
| `java -jar Libra.jar` | Start using the application's automatic interface selection. |
| `java -jar Libra.jar --gui` | Launch the graphical console interface. |
| `java -jar Libra.jar --console` | Launch the terminal-based interface. |

## Data Storage

When launched from the packaged JAR, Libra stores its application data in a `data` directory alongside the JAR file. When launched from a development environment, the data directory is created in the working directory.

Keep the `data` directory if you want to retain the application's records between runs. Back it up before moving or replacing the application files.

## Project Structure

The packaged application is organized into the following Java packages:

```text
com.libra
├── Main
├── exception
│   ├── AccessDeniedException
│   ├── AuthenticationException
│   ├── LibraryException
│   ├── NotFoundException
│   ├── RuleViolationException
│   └── ValidationException
├── model
│   ├── Admin
│   ├── Book
│   ├── BookCopy
│   ├── BorrowRequest
│   ├── Fine
│   ├── Loan
│   ├── Notification
│   ├── Payment
│   ├── Reservation
│   ├── Student
│   └── User
├── repository
│   └── Repository
├── service
│   ├── AccessControl
│   ├── AuthService
│   ├── BackupService
│   ├── CatalogService
│   ├── CirculationService
│   ├── FineService
│   ├── NotificationService
│   ├── RecommendationService
│   └── ReportService
├── ui
│   ├── AdminMenu
│   ├── BaseMenu
│   ├── Console
│   ├── GuiConsole
│   ├── MainMenu
│   └── StudentMenu
└── util
    ├── CsvUtil
    ├── LibraryClock
    ├── LibraryConfig
    ├── PasswordHasher
    └── Validator
```

## Technology

- **Language:** Java
- **Minimum runtime:** Java 21
- **User interface:** Terminal-based interface and Swing GUI console
- **Data export:** CSV

## Notes

- The repository currently contains a packaged JAR (`Libra.jar`). The structure above describes the packages and classes contained in that JAR.
- No default administrator username or password is documented here. Use the account-registration and login options provided by the application, or consult the project owner for administrator access.
- This README describes functionality identifiable from the packaged application. Exact business rules, configuration values, and account credentials should be confirmed against the original source code or project documentation.

## License

No license information was included with the packaged JAR. Add a license file and update this section if you intend to distribute the project publicly.
