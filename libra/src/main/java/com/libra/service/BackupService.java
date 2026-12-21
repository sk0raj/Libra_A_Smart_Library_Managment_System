package com.libra.service;

import com.libra.exception.LibraryException;
import com.libra.model.Permission;
import com.libra.model.User;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Copies every data file into a time-stamped backup folder. */
public class BackupService {
    private final Path dataDir;
    private final Path backupRoot;
    private final AuditLog audit;

    public BackupService(Path dataDir, Path backupRoot, AuditLog audit) {
        this.dataDir = dataDir;
        this.backupRoot = backupRoot;
        this.audit = audit;
    }

    public Path backup(User actor) {
        AccessControl.require(actor, Permission.MANAGE_SYSTEM);
        Path target = backupRoot.resolve(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")));
        try {
            Files.createDirectories(target);
            try (DirectoryStream<Path> files = Files.newDirectoryStream(dataDir, "*.{dat,log}")) {
                for (Path f : files) Files.copy(f, target.resolve(f.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new LibraryException("Backup failed: " + e.getMessage());
        }
        audit.log(actor, "BACKUP", target.toString());
        return target;
    }
}
