
package com.example;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class MioThread extends Thread {

    private Socket s;

    private static final String VERSIONE = "ARCH/1.0";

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
                new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8))
        ) {
            String richiesta = in.readLine();

            if (richiesta == null) {
                return;
            }

            System.out.println("Richiesta ricevuta: " + richiesta);

            String[] parti = richiesta.trim().split("\\s+");

            
            if (parti.length != 3) {
                inviaRisposta(out, "400", "Bad Request",
                        "Richiesta non valida.");
                return;
            }

            String comando = parti[0];
            String risorsa = parti[1];
            String versione = parti[2];

            
            if (!risorsa.startsWith("/")) {
                inviaRisposta(out, "400", "Bad Request",
                        "La risorsa deve iniziare con /.");
                return;
            }

            
            if (!versione.startsWith("ARCH/")) {
                inviaRisposta(out, "400", "Bad Request",
                        "Versione del protocollo non valida.");
                return;
            }

            
            if (!versione.equals(VERSIONE)) {
                inviaRisposta(out, "505", "Version Not Supported",
                        "Versione del protocollo non supportata.");
                return;
            }

            
            if (!comando.equals("LEGGI")) {
                inviaRisposta(out, "501", "Not Implemented",
                        "Comando non supportato.");
                return;
            }

            
            String nome = risorsa.substring(1);

            if (!nomeValido(nome)) {
                inviaRisposta(out, "400", "Bad Request",
                        "Nome della risorsa non valido.");
                return;
            }

            File cartella = new File("documenti");
            File fileTrovato = null;
            String tipoMime = null;

            for (int i = 0; i < TIPI.length; i++) {
                File file = new File(cartella, nome + "." + TIPI[i][0]);

                if (file.isFile()) {
                    fileTrovato = file;
                    tipoMime = TIPI[i][1];
                    break;
                }
            }

            if (fileTrovato == null) {
                inviaRisposta(out, "404", "Not Found",
                        "Il file \"" + nome + "\" non esiste.");
                return;
            }

            byte[] dati;

            try {
                dati = Files.readAllBytes(fileTrovato.toPath());
            } catch (IOException e) {
                inviaRisposta(out, "500", "Internal Server Error",
                        "Errore durante la lettura del file.");
                return;
            }

            inviaRisposta(out, "200", "OK", tipoMime, dati);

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

    private void inviaRisposta(PrintWriter out, String codice,
            String frase, String contenuto) throws IOException {

        inviaRisposta(out, codice, frase,
                "text/plain; charset=utf-8",
                contenuto.getBytes(StandardCharsets.UTF_8));
    }

    private void inviaRisposta(PrintWriter out, String codice,
            String frase, String tipoMime, byte[] dati) throws IOException {

        out.println(VERSIONE + " " + codice + " " + frase);
        out.println("Content-Type: " + tipoMime);
        out.println("Content-Length: " + dati.length);
        out.println();

        out.flush();

        s.getOutputStream().write(dati);
        s.getOutputStream().flush();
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
