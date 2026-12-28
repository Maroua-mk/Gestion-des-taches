package ma.emsi.taskmanager.service;

import ma.emsi.taskmanager.exception.AccesDonneesException;
import ma.emsi.taskmanager.util.AppConfig;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service de journalisation des opérations dans un fichier persistant (Chapitre 3 — Entrées/Sorties).
 * Écrit en mode APPEND UTF-8 dans data/journal_operations.log de manière thread-safe.
 */
public class JournalService {

    private static final DateTimeFormatter FORMAT_HORODATAGE =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Path fichierJournal;

    public JournalService() {
        this(AppConfig.getDossierData().resolve("journal_operations.log"));
    }

    public JournalService(Path fichierJournal) {
        this.fichierJournal = fichierJournal;
    }

    public synchronized void journaliser(String categorie, String message) {
        try {
            if (fichierJournal.getParent() != null) {
                Files.createDirectories(fichierJournal.getParent());
            }
            String horodatage = LocalDateTime.now().format(FORMAT_HORODATAGE);
            String ligne = "[" + horodatage + "] [" + categorie.toUpperCase() + "] " + message + System.lineSeparator();
            try (BufferedWriter writer = Files.newBufferedWriter(
                    fichierJournal,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND)) {
                writer.write(ligne);
            }
        } catch (IOException e) {
            throw new AccesDonneesException("Impossible d'écrire dans le journal des opérations : " + e.getMessage(), e);
        }
    }

    public void info(String message) {
        journaliser("INFO", message);
    }

    public void actionMetier(String action, String detail) {
        journaliser(action, detail);
    }

    public synchronized List<String> lireDernieresLignes(int maxLignes) {
        if (!Files.exists(fichierJournal)) {
            return List.of();
        }
        try {
            List<String> toutes = Files.readAllLines(fichierJournal, StandardCharsets.UTF_8);
            int debut = Math.max(0, toutes.size() - Math.max(1, maxLignes));
            return toutes.stream()
                    .skip(debut)
                    .collect(Collectors.toList());
        } catch (IOException e) {
            throw new AccesDonneesException("Impossible de relire le journal : " + e.getMessage(), e);
        }
    }

    public Path getFichierJournal() {
        return fichierJournal;
    }
}
