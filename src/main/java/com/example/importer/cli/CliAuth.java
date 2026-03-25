package com.example.importer.cli;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.importer.service.importflow.ImportService;

public class CliAuth {
    private static final Logger LOGGER = LoggerFactory.getLogger(CliAuth.class);

    private final ImportService importService;
    private final CliPrompter prompter;

    public CliAuth(ImportService importService, CliPrompter prompter) {
        this.importService = importService;
        this.prompter = prompter;
    }

    public String[] authenticateUser() {
        String username;
        String password;
        int loginAttempts = 0;
        final int maxAttempts = 3;
        while (loginAttempts < maxAttempts) {
            String[] credentials = prompter.promptCredentials();
            username = credentials[0];
            password = credentials[1];
            if (username == null || username.trim().isEmpty() || password == null || password.trim().isEmpty()) {
                LOGGER.warn("Username e password non possono essere vuoti. Riprova.");
                continue;
            }
            try {
                importService.verifyLogin(username, password);
                return new String[] { username, password };
            } catch (com.example.importer.exception.ImportFailedException e) {
                String msg = e.getMessage();
                if (msg != null && msg.contains("CLIENT ERROR") && (msg.contains("401") || msg.contains("403"))) {
                    loginAttempts++;
                    LOGGER.warn("Authentication failed: wrong username or password.");
                    if (loginAttempts >= maxAttempts) {
                        LOGGER.error("ERROR: Authentication failed 3 times. Exiting program.");
                        throw new ExitRequest();
                    }
                    boolean retry = prompter.promptYesNo("Do you want to try again? (y/n):");
                    if (!retry) {
                        LOGGER.error("ERROR: Operation cancelled by user. Exiting program.");
                        throw new ExitRequest();
                    }
                } else {
                    throw e;
                }
            }
        }
        throw new ExitRequest();
    }
}
