
package com.example;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class MioThread extends Thread {

    private Socket s;

    private static final String[][] TIPI = {
        {"txt", "text/plain; charset=utf-8"},
        {"md", "text/markdown; charset=utf-8"},
        {"csv", "text/csv; charset=utf-8"}
    };

    public MioThread(Socket s) {
        this.s = s;
    }

    @Override
    public void run() {
        try (
            BufferedReader in = new BufferedReader(
                new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter out = new PrintWriter(
                new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true)
        ) {
            String richiesta = in.readLine();

            if (richiesta == null) {
                return;
            }

            System.out.println("Richiesta ricevuta: " + richiesta);

            if (richiesta.trim().isEmpty()) {
                inviaErrore(out, "ERR SYNTAX");
                return;
            }

            String[] parti = richiesta.trim().split("\\s+");

            if (!parti[0].equals("LEGGI")) {
                inviaErrore(out, "ERR UNKNOWNCMD");
                return;
            }

            if (parti.length != 2 || !nomeValido(parti[1])) {
                inviaErrore(out, "ERR SYNTAX");
                return;
            }

            String nome = parti[1];

            File cartella = new File("documenti");
            File fileTrovato = null;
            String tipoTrovato = null;

            // Cerca il file usando la tabella dei tipi
            for (int i = 0; i < TIPI.length; i++) {
                File file = new File(cartella, nome + "." + TIPI[i][0]);

                if (file.isFile()) {
                    fileTrovato = file;
                    tipoTrovato = TIPI[i][1];
                    break;
                }
            }

            if (fileTrovato == null) {
                inviaErrore(out, "ERR NOTFOUND");
                return;
            }

            boolean rispostaIniziata = false;

            try (BufferedReader lettoreFile = new BufferedReader(
                    new InputStreamReader(
                        new FileInputStream(fileTrovato),
                        StandardCharsets.UTF_8))) {

                out.println("OK FILE");
                out.println("Content-Type: " + tipoTrovato);
                out.println();

                rispostaIniziata = true;

                String riga;

                while ((riga = lettoreFile.readLine()) != null) {
                    out.println(riga);
                }

            } catch (IOException e) {
                if (!rispostaIniziata) {
                    inviaErrore(out, "ERR READ");
                } else {
                    System.out.println("Errore durante la lettura del file: "
                            + e.getMessage());
                }
            }

        } catch (IOException e) {
            System.out.println("Errore di comunicazione: " + e.getMessage());
        } finally {
            try {
                s.close();
            } catch (IOException e) {
                System.out.println("Errore nella chiusura del socket: "
                        + e.getMessage());
            }
        }
    }

    private void inviaErrore(PrintWriter out, String codiceErrore) {
        out.println(codiceErrore);
        out.println();
    }

    private boolean nomeValido(String nome) {
        if (nome.isEmpty() || nome.contains(".")
                || nome.contains(" ") || nome.contains("/")
                || nome.contains("\\")) {
            return false;
        }

        return true;
    }
}
