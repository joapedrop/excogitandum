package com.excogitandum.conector;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class ExcogitandumConfig {
    private static final String URL = "jdbc:mysql://localhost:3306/excogitandum?useSSL=false&serverTimezone=UTC";
    private static final String USER = "Espethor";
    private static final String PASSWORD = "2201joao";

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}