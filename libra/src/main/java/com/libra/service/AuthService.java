package com.libra.service;

import com.libra.exception.AuthenticationException;
import com.libra.exception.NotFoundException;
import com.libra.exception.ValidationException;
import com.libra.model.Admin;
import com.libra.model.Permission;
import com.libra.model.Role;
import com.libra.model.Student;
import com.libra.model.User;
import com.libra.repository.Repository;
import com.libra.util.LibraryClock;
import com.libra.util.LibraryConfig;
import com.libra.util.PasswordHasher;
import com.libra.util.Validator;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/** Registration, login with lockout, password change and student account management. */
public class AuthService {
    private static final String GENERIC_ERROR = "Invalid username, password or role.";
    private final Repository<User> users;
    private final LibraryClock clock;
    private final AuditLog audit;

    public AuthService(Repository<User> users, LibraryClock clock, AuditLog audit) {
        this.users = users;
        this.clock = clock;
        this.audit = audit;
    }

    public synchronized User login(String username, String password, Role expectedRole) {
        User user = findByUsername(username == null ? "" : username).orElseThrow(() -> new AuthenticationException(GENERIC_ERROR));
        LocalDateTime now = clock.now();
        if (user.isLocked(now)) {
            throw new AuthenticationException("Account is locked until "
                    + user.getLockedUntil().format(DateTimeFormatter.ofPattern("HH:mm")) + " after too many failed attempts.");
        }
        if (!PasswordHasher.matches(password == null ? "" : password, user.getSalt(), user.getPasswordHash())) {
            user.setFailedAttempts(user.getFailedAttempts() + 1);
            if (user.getFailedAttempts() >= LibraryConfig.MAX_FAILED_LOGINS) {
                user.setLockedUntil(now.plusMinutes(LibraryConfig.LOCK_MINUTES));
                user.setFailedAttempts(0);
                users.save(user);
                audit.log(null, "ACCOUNT_LOCKED", user.getUsername());
                throw new AuthenticationException("Too many failed attempts. Account locked for " + LibraryConfig.LOCK_MINUTES + " minutes.");
            }
            users.save(user);
            throw new AuthenticationException(GENERIC_ERROR);
        }
        if (user.getRole() != expectedRole) throw new AuthenticationException(GENERIC_ERROR);
        if (!user.isActive()) throw new AuthenticationException("This account has been deactivated. Please contact the library.");
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        users.save(user);
        audit.log(user, "LOGIN", "signed in");
        return user;
    }

    public synchronized Student registerStudent(String fullName, String username, String email, String password, String department) {
        String name = Validator.requireText(fullName, "Full name");
        String uname = Validator.requireUsername(username);
        String mail = Validator.requireEmail(email);
        Validator.requirePassword(password);
        String dept = Validator.requireText(department, "Department");
        ensureUsernameFree(uname);
        int id = users.nextId();
        String salt = PasswordHasher.newSalt();
        String code = "S" + clock.today().getYear() + String.format("%04d", id);
        Student s = new Student(id, uname, name, mail, PasswordHasher.hash(password, salt), salt, code, dept, clock.today());
        users.save(s);
        audit.log(s, "REGISTER", "student " + code);
        return s;
    }

    /** Used by the seeder and set-up code; not reachable from the student menu. */
    public synchronized Admin createAdmin(String fullName, String username, String email, String password) {
        ensureUsernameFree(Validator.requireUsername(username));
        int id = users.nextId();
        String salt = PasswordHasher.newSalt();
        Admin a = new Admin(id, username.trim(), fullName, email, PasswordHasher.hash(password, salt), salt);
        users.save(a);
        return a;
    }

    public synchronized void changePassword(User user, String oldPassword, String newPassword) {
        if (!PasswordHasher.matches(oldPassword, user.getSalt(), user.getPasswordHash()))
            throw new AuthenticationException("Current password is incorrect.");
        Validator.requirePassword(newPassword);
        String salt = PasswordHasher.newSalt();
        user.setCredentials(PasswordHasher.hash(newPassword, salt), salt);
        users.save(user);
        audit.log(user, "PASSWORD_CHANGE", "password updated");
    }

    public synchronized void setStudentActive(User actor, int studentId, boolean active) {
        AccessControl.require(actor, Permission.MANAGE_STUDENTS);
        Student s = findStudent(studentId);
        s.setActive(active);
        users.save(s);
        audit.log(actor, active ? "ACTIVATE" : "DEACTIVATE", s.getStudentCode());
    }

    public Optional<User> findByUsername(String username) {
        return users.findAll().stream().filter(u -> u.getUsername().equalsIgnoreCase(username.trim())).findFirst();
    }

    public List<Student> students() {
        return users.findAll().stream().filter(u -> u instanceof Student).map(u -> (Student) u).toList();
    }

    public Student findStudent(int id) {
        return users.findById(id).filter(u -> u instanceof Student).map(u -> (Student) u)
                .orElseThrow(() -> new NotFoundException("Student #" + id + " was not found."));
    }

    private void ensureUsernameFree(String username) {
        if (findByUsername(username).isPresent()) throw new ValidationException("Username \"" + username + "\" is already taken.");
    }
}
