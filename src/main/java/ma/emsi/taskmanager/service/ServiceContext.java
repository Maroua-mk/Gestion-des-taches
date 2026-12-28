package ma.emsi.taskmanager.service;

import ma.emsi.taskmanager.dao.CommentaireDao;
import ma.emsi.taskmanager.dao.DatabaseConnection;
import ma.emsi.taskmanager.dao.MembreDao;
import ma.emsi.taskmanager.dao.ProjetDao;
import ma.emsi.taskmanager.dao.TacheDao;

/**
 * Façade d'assemblage des services métier et DAO.
 * Partagée à l'identique par l'application Console (Phase 1) et l'interface JavaFX (Phase 2),
 * garantissant zéro duplication de règles métier et zéro dépendance de la logique vers l'interface.
 */
public class ServiceContext {

    private static ServiceContext instance;

    private final JournalService journalService;
    private final StatistiquesService statistiquesService;
    private final ProjetService projetService;
    private final TacheService tacheService;
    private final ExportImportService exportImportService;
    private final SimulateurEquipeService simulateurEquipeService;
    private final AssistantIAService assistantIAService;

    public ServiceContext() {
        DatabaseConnection.initialiserBaseSiNecessaire();
        this.journalService = new JournalService();
        this.statistiquesService = new StatistiquesService();

        ProjetDao projetDao = new ProjetDao();
        MembreDao membreDao = new MembreDao();
        TacheDao tacheDao = new TacheDao();
        CommentaireDao commentaireDao = new CommentaireDao();

        this.projetService = new ProjetService(projetDao, membreDao, journalService);
        this.tacheService = new TacheService(tacheDao, commentaireDao, journalService);
        this.exportImportService = new ExportImportService(journalService);
        this.simulateurEquipeService = new SimulateurEquipeService(journalService);
        this.assistantIAService = new AssistantIAService(statistiquesService, journalService);
    }

    public static synchronized ServiceContext getInstance() {
        if (instance == null) {
            instance = new ServiceContext();
        }
        return instance;
    }

    public JournalService getJournalService() {
        return journalService;
    }

    public StatistiquesService getStatistiquesService() {
        return statistiquesService;
    }

    public ProjetService getProjetService() {
        return projetService;
    }

    public TacheService getTacheService() {
        return tacheService;
    }

    public ExportImportService getExportImportService() {
        return exportImportService;
    }

    public SimulateurEquipeService getSimulateurEquipeService() {
        return simulateurEquipeService;
    }

    public AssistantIAService getAssistantIAService() {
        return assistantIAService;
    }
}
