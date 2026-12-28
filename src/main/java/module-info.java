module ma.emsi.taskmanager {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires mysql.connector.j;
    requires java.net.http;

    opens ma.emsi.taskmanager.ui to javafx.fxml, javafx.graphics;
    opens ma.emsi.taskmanager.ui.controller to javafx.fxml;
    opens ma.emsi.taskmanager.model to javafx.base;

    exports ma.emsi.taskmanager.model;
    exports ma.emsi.taskmanager.exception;
    exports ma.emsi.taskmanager.generic;
    exports ma.emsi.taskmanager.dao;
    exports ma.emsi.taskmanager.service;
    exports ma.emsi.taskmanager.util;
    exports ma.emsi.taskmanager.console;
    exports ma.emsi.taskmanager.ui;
    exports ma.emsi.taskmanager.ui.controller;
}
