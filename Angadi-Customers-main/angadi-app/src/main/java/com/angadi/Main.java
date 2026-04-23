package com.angadi;

import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.handler.ContextHandlerCollection;
import org.eclipse.jetty.webapp.WebAppContext;
import org.glassfish.jersey.jackson.JacksonFeature;
import org.glassfish.jersey.server.ResourceConfig;
import org.glassfish.jersey.servlet.ServletContainer;
import org.eclipse.jetty.servlet.ServletHolder;

import java.io.File;
import java.net.URL;

/**
 * Main bootstrap for Jetty + Jersey.
 *
 * Serves static files from:
 *  - development path: ./src/main/resources (if present)
 *  - packaged path:   resources in classpath root (if running from jar)
 *
 * APIs are available under /api/*
 */
public class Main {

    public static void main(String[] args) throws Exception {
        int port = 8080; // change if needed or make configurable

        Server server = new Server(port);

        // Create ResourceConfig for Jersey resources (or use AppConfig.class if you have it)
        ResourceConfig config = new ResourceConfig()
                .register(JacksonFeature.class)
                // register your resource packages or classes
                .packages("com.angadi.resource");

        ServletHolder jersey = new ServletHolder(new ServletContainer(config));
        jersey.setInitOrder(0);

        // WebAppContext serves both static files and acts as servlet context for Jersey
        WebAppContext webapp = new WebAppContext();
        webapp.setContextPath("/");

        // 1) Prefer development folder if present
        File devResources = new File("src/main/resources");
        if (devResources.exists() && devResources.isDirectory()) {
            String abs = devResources.getAbsolutePath();
            webapp.setResourceBase(abs);
            System.out.println("Using development resource base: " + abs);
        } else {
            // 2) Try to serve files from the classpath by looking for a known file
            URL loginHtmlUrl = Main.class.getResource("/login.html");
            if (loginHtmlUrl != null) {
                // Extract the base URL from the file URL  
                String urlString = loginHtmlUrl.toExternalForm();
                // For JAR URLs, we need the format: jar:file:/path/to/jar.jar!/
                if (urlString.startsWith("jar:")) {
                    // Extract everything before the file name
                    int bangIndex = urlString.indexOf("!");
                    if (bangIndex > 0) {
                        String baseUrl = urlString.substring(0, bangIndex + 2); // include "!/"
                        webapp.setResourceBase(baseUrl);
                        System.out.println("Using classpath JAR resource base: " + baseUrl);
                    } else {
                        webapp.setResourceBase(new File(".").getAbsolutePath());
                        System.out.println("Using fallback resource base (bad JAR URL): " + new File(".").getAbsolutePath());
                    }
                } else {
                    // For file URLs, remove the filename
                    String baseUrl = urlString.substring(0, urlString.lastIndexOf("/"));
                    webapp.setResourceBase(baseUrl);
                    System.out.println("Using classpath file resource base: " + baseUrl);
                }
            } else {
                // As a last resort, serve from current working directory (not ideal)
                webapp.setResourceBase(new File(".").getAbsolutePath());
                System.out.println("Using fallback resource base: " + new File(".").getAbsolutePath());
            }
        }

        // ensure welcome file (index.html) is served
        webapp.setWelcomeFiles(new String[] { "login.html", "index.html" });

        // register Jersey servlet to handle /api/*
        webapp.addServlet(jersey, "/api/*");

        // add to server
        ContextHandlerCollection contexts = new ContextHandlerCollection();
        contexts.addHandler(webapp);
        server.setHandler(contexts);

        // start
        server.start();
        System.out.println("Server started at http://localhost:" + port + " (APIs under /api/)");
        server.join();
    }
}
