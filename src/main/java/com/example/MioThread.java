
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
import java.util.HashMap;
import java.util.Locale;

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

            System.out.println("Richiesta: " + richiesta);

            HashMap<String, String> intestazioni = new HashMap<>();
            boolean intestazioneNonValida = false;
            String riga;

            
            while ((riga = in.readLine()) != null && !riga.isEmpty()) {
                System.out.println("Intestazione: " + riga);

                int posizione = riga.indexOf(':');

                if (posizione <= 0) {
                    intestazioneNonValida = true;
                } else {
                    String nome = riga.substring(0, posizione)
                            .trim().toLowerCase(Locale.ROOT);
                    String valore = riga.substring(posizione + 1).trim();

                    if (nome.isEmpty()) {
                        intestazioneNonValida = true;
                    } else {
                        intestazioni.put(nome, valore);
                    }
                }
            }

            
            if (riga == null) {
                return;
            }

            System.out.println("Intestazione: (riga vuota)");

            if (intestazioneNonValida) {
                inviaRisposta(out, "400", "Bad Request",
                        "Intestazione non valida.");
                return;
            }

            String userAgent = intestazioni.get("user-agent");

            if (userAgent != null) {
                System.out.println("User-Agent: " + userAgent);
            }

            
            String[] parti;

            if (richiesta.trim().isEmpty()) {
                parti = new String[0];
            } else {
                parti = richiesta.trim().split("\\s+");
            }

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

            String accept = intestazioni.get("accept");

        
            if (accept == null || contieneQualsiasiTipo(accept)) {

                for (int i = 0; i < TIPI.length; i++) {
                    File file = new File(cartella, nome + "." + TIPI[i][0]);

                    if (file.isFile()) {
                        fileTrovato = file;
                        tipoMime = TIPI[i][1];
                        break;
                    }
                }

            } else {

                
                String[] tipiAccettati = accept.split(",");

                for (int i = 0; i < tipiAccettati.length; i++) {
                    String mime = tipiAccettati[i].trim();
                    int puntoVirgola = mime.indexOf(';');

                    if (puntoVirgola >= 0) {
                        mime = mime.substring(0, puntoVirgola).trim();
                    }

                    mime = mime.toLowerCase(Locale.ROOT);

                    for (int j = 0; j < TIPI.length; j++) {
                        String mimeDisponibile = TIPI[j][1].split(";")[0]
                                .trim().toLowerCase(Locale.ROOT);

                        if (mime.equals(mimeDisponibile)) {
                            File file = new File(cartella,
                                    nome + "." + TIPI[j][0]);

                            if (file.isFile()) {
                                fileTrovato = file;
                                tipoMime = TIPI[j][1];
                                break;
                            }
                        }
                    }

                    if (fileTrovato != null) {
                        break;
                    }
                }
            }

            if (fileTrovato == null) {
                boolean esisteAltroTipo = false;

                for (int i = 0; i < TIPI.length; i++) {
                    File file = new File(cartella, nome + "." + TIPI[i][0]);

                    if (file.isFile()) {
                        esisteAltroTipo = true;
                        break;
                    }
                }

                if (esisteAltroTipo) {
                    inviaRisposta(out, "406", "Not Acceptable",
                            "Nessun formato disponibile è accettato.");
                } else {
                    inviaRisposta(out, "404", "Not Found",
                            "Il file \"" + nome + "\" non esiste.");
                }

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

    private boolean contieneQualsiasiTipo(String accept) {
        String[] tipi = accept.split(",");

        for (int i = 0; i < tipi.length; i++) {
            String mime = tipi[i].trim();
            int puntoVirgola = mime.indexOf(';');

            if (puntoVirgola >= 0) {
                mime = mime.substring(0, puntoVirgola).trim();
            }

            if (mime.equals("*/*")) {
                return true;
            }
        }

        return false;
    }

    private void inviaRisposta(PrintWriter out, String codice,
            String frase, String contenuto) throws IOException {

        inviaRisposta(out, codice, frase,
                "text/plain; charset=utf-8",
                contenuto.getBytes(StandardCharsets.UTF_8));
    }

    private void inviaRisposta(PrintWriter out, String codice,
            String frase, String tipoMime, byte[] dati) throws IOException {

        System.out.println("Risposta: " + codice);

        out.println(VERSIONE + " " + codice + " " + frase);
        out.println("Content-Type: " + tipoMime);
        out.println("Content-Length: " + dati.length);
        out.println();
        out.flush();

        if (out.checkError()) {
            throw new IOException("Errore durante l'invio delle intestazioni.");
        }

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
