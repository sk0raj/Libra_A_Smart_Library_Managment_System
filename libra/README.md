# Libra - University Library Management System (Java)

Core Java 17, no external libraries, no database server. Records are saved in a `data` folder next to `Libra.jar`.

## Run it (Windows, Mac, Linux)
1. Install Java (JDK or JRE **17 or newer**).
2. **Double-click `Libra.jar`.** A window opens with the Libra menus. Type a number in the box at the bottom and press Enter.

If double-click does nothing or opens the wrong program: right-click `Libra.jar` > Open with > *Java(TM) Platform SE binary*.
Or open a terminal in this folder and run `java -jar Libra.jar`.

## Demo accounts
| Role | Username | Password |
|---|---|---|
| Administrator | admin | admin123 |
| Student | student | student123 |
| Other students | rafiul, ayesha, nusrat, mahin | student123 |

## Reset the demo
Close the program and delete the `data` folder (it is re-created with sample data).

## Rebuild from source (optional)
```
javac -d out -sourcepath src/main/java src/main/java/com/libra/Main.java
java -cp out com.libra.Main --console
```
(Tests: add `src/test/java/com/libra/TestRunner.java` to the javac command and run `java -cp out com.libra.TestRunner`.)

## Source layout
```
src/main/java/com/libra/
  Main.java        start-up (window or terminal)
  model/           User, Admin, Student, Book, BookCopy, Loan, Fine, ...
  repository/      Repository<T> - one generic class stores every entity in a file
  service/         business rules: Auth, Catalog, Circulation, Fine, Recommendation, Report, Notification, Backup
  ui/              console menus + GuiConsole (window wrapper)
  util/            LibraryConfig (all rules), clock, password hashing, CSV, validation
  exception/       custom exceptions
src/test/java/com/libra/TestRunner.java   31 automated tests
```
