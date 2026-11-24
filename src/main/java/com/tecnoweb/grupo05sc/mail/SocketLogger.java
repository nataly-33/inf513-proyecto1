package com.tecnoweb.grupo05sc.mail;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Gestor de trazabilidad y logs para la comunicacion de Sockets TCP (POP3 y SMTP)
 * y auditoria tecnica requerida por la catedra:
 * 
 * 1. logs/access.log:
 *    Registro de cada correo procesado, remitente, comando ejecutado y estado final (SUCCESS / ERROR).
 * 2. logs/error.log:
 *    Registro detallado de sintaxis invalida, excepciones de negocio y fallos SQL capturados.
 * 3. logs/socket_traffic.log:
 *    Auditoria en vivo de sockets TCP de bajo nivel (comandos C: y respuestas S:).
 */
public final class SocketLogger {

    private static final String LOG_DIR = "logs";
    private static final String SOCKET_LOG_FILE = "logs/socket_traffic.log";
    private static final String ACCESS_LOG_FILE = "logs/access.log";
    private static final String ERROR_LOG_FILE = "logs/error.log";
    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

    private static boolean verboseConsole = false;
    private static PrintWriter socketWriter = null;
    private static PrintWriter accessWriter = null;
    private static PrintWriter errorWriter = null;

    static {
        try {
            File dir = new File(LOG_DIR);
            if (!dir.exists()) {
                dir.mkdirs();
            }
            // Modo append: true para acumular sesiones de ejecucion y auditoria
            socketWriter = new PrintWriter(new FileWriter(SOCKET_LOG_FILE, true), true);
            accessWriter = new PrintWriter(new FileWriter(ACCESS_LOG_FILE, true), true);
            errorWriter = new PrintWriter(new FileWriter(ERROR_LOG_FILE, true), true);

            logSocket(">>> [INICIO DE SESION DE SOCKETS: " + DATE_FORMAT.format(new Date()) + "] <<<");
        } catch (Exception e) {
            System.err.println("[SOCKET_LOGGER] No se pudo inicializar archivos de log: " + e.getMessage());
        }
    }

    private SocketLogger() {}

    public static void setVerboseConsole(boolean verbose) {
        verboseConsole = verbose;
    }

    public static boolean isVerboseConsole() {
        return verboseConsole;
    }

    /**
     * Registra un comando enviado por el cliente socket (C: ...)
     */
    public static void client(String command) {
        String entry = "C: " + command;
        logSocket(entry);
        if (verboseConsole) {
            System.out.println(entry);
        }
    }

    /**
     * Registra una respuesta recibida del servidor socket (S : ...)
     */
    public static void server(String response) {
        String entry = "S : " + response;
        logSocket(entry);
        if (verboseConsole) {
            System.out.println(entry);
        }
    }

    /**
     * Registra un evento operacional de alto nivel para la consola principal (Terminal 1)
     */
    public static void info(String message) {
        String timestamp = new SimpleDateFormat("HH:mm:ss").format(new Date());
        String entry = "[" + timestamp + "] " + message;
        System.out.println(entry);
        logSocket(entry);
    }

    /**
     * Registra una advertencia o error en la consola principal y en logs/error.log
     */
    public static void error(String message) {
        String timestamp = new SimpleDateFormat("HH:mm:ss").format(new Date());
        String entry = "[" + timestamp + "] [ERROR] " + message;
        System.err.println(entry);
        logSocket(entry);
        logError(message);
    }

    /**
     * Registra una transaccion procesada en logs/access.log (Requisito de Auditoria Seccion 5)
     */
    public static synchronized void access(String fromEmail, String subject, boolean success, String responseSubject) {
        String timestamp = DATE_FORMAT.format(new Date());
        String status = success ? "SUCCESS" : "ERROR";
        String line = String.format("[%s] STATUS: %-7s | FROM: %-32s | CMD: %-35s | RESP: %s",
            timestamp, status, fromEmail, subject, responseSubject);
        if (accessWriter != null) {
            accessWriter.println(line);
        }
    }

    /**
     * Registra una excepcion o fallo en logs/error.log (Requisito de Auditoria Seccion 5)
     */
    public static synchronized void logError(String message) {
        String timestamp = DATE_FORMAT.format(new Date());
        String line = "[" + timestamp + "] [ERROR] " + message;
        if (errorWriter != null) {
            errorWriter.println(line);
        }
    }

    /**
     * Registra una excepcion detallada con stacktrace en logs/error.log
     */
    public static synchronized void logError(String message, Throwable t) {
        String timestamp = DATE_FORMAT.format(new Date());
        if (errorWriter != null) {
            errorWriter.println("[" + timestamp + "] [EXCEPTION] " + message);
            if (t != null) {
                StringWriter sw = new StringWriter();
                PrintWriter pw = new PrintWriter(sw);
                t.printStackTrace(pw);
                errorWriter.println(sw.toString());
            }
        }
    }

    private static synchronized void logSocket(String line) {
        if (socketWriter != null) {
            socketWriter.println(line);
        }
    }
}
