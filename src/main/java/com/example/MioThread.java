
package com.example;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Locale;

public class MioThread extends Thread {

    private static final String VERSIONE = "HTTP/1.0";

    private static final String[][] TIPI = {
        {"txt", "text/plain; charset=utf-8"},
        {"md", "text/markdown; charset=utf-8"},
        {"csv", "text/csv; charset=utf-8"}
    };

    private Socket socket;

    public MioThread(Socket socket) {
        this.socket = socket;
    }

    @Override
    public void run() {

        try {
            BufferedReader in = new BufferedReader(
                new InputStreamReader(
                    socket.getInputStream(),
                    StandardCharsets.UTF_8
                )
            );

            OutputStream out = socket.getOutputStream();

            
            String richiesta = in.readLine();

            if (richiesta == null) {
                socket.close();
                return;
            }

            System.out.println("Richiesta: " + richiesta);

            HashMap<String, String> intestazioni = new HashMap<>();
            boolean intestazioneErrata = false;
            boolean fineIntestazioni = false;

            
            while (true) {

                String riga = in.readLine();

                if (riga == null) {
                    socket.close();
                    return;
                }

                if (riga.isEmpty()) {
                    System.out.println();
                    fineIntestazioni = true;
                    break;
                }

                System.out.println("Intestazione: " + riga);

                int posizione = riga.indexOf(':');

                if (posizione == -1) {
                    intestazioneErrata = true;
                } else {
                    String nome = riga.substring(0, posizione)
                        .trim().toLowerCase(Locale.ROOT);

                    String valore = riga.substring(posizione + 1).trim();

                    intestazioni.put(nome, valore);
                }
            }

            if (!fineIntestazioni) {
                socket.close();
                return;
            }

            if (intestazioneErrata) {
                inviaRisposta(out, 400, "Bad Request",
                    "text/plain; charset=utf-8",
                    "Intestazione non valida".getBytes(StandardCharsets.UTF_8));
                socket.close();
                return;
            }

            
            if (intestazioni.containsKey("user-agent")) {
                System.out.println("User-Agent: "
                    + intestazioni.get("user-agent"));
            }

            
            String[] parti = richiesta.trim().split("\\s+");

            if (parti.length != 3) {
                inviaErrore(out, 400, "Bad Request");
                socket.close();
                return;
            }

            String comando = parti[0];
            String risorsa = parti[1];
            String versione = parti[2];

            if (!risorsa.startsWith("/")) {
                inviaErrore(out, 400, "Bad Request");
                socket.close();
                return;
            }

            if (!versione.startsWith("HTTP/")) {
                inviaErrore(out, 400, "Bad Request");
                socket.close();
                return;
            }

            if (!versione.equals("HTTP/1.0")
                    && !versione.equals("HTTP/1.1")) {
                inviaErrore(out, 505, "HTTP Version Not Supported");
                socket.close();
                return;
            }

            if (!comando.equals("GET")) {
                inviaErrore(out, 501, "Not Implemented");
                socket.close();
                return;
            }

            
            String nome = risorsa.substring(1);

            if (!nome.isEmpty() && nome.contains(".")) {
                inviaErrore(out, 400, "Bad Request");
                socket.close();
                return;
            }

            if (nome.isEmpty() || nome.contains("..")
                    || nome.contains("/")
                    || nome.contains("\\")
                    || nome.contains(" ")) {
                inviaErrore(out, 400, "Bad Request");
                socket.close();
                return;
            }

            
            String accept = intestazioni.get("accept");

            File fileScelto = null;
            String tipoScelto = null;

            
            
            if (accept == null || contieneQualsiasiTipo(accept)) {

                for (String[] tipo : TIPI) {

                    File file = new File("documenti",
                        nome + "." + tipo[0]);

                    if (file.exists() && file.isFile()) {
                        fileScelto = file;
                        tipoScelto = tipo[1];
                        break;
                    }
                }

            } else {

                
                String[] tipiAccettati = accept.split(",");

                for (String accettato : tipiAccettati) {

                    String mime = accettato.split(";")[0]
                        .trim().toLowerCase(Locale.ROOT);

                    for (String[] tipo : TIPI) {

                        String mimeServer = tipo[1].split(";")[0];

                        if (mime.equals(mimeServer)) {

                            File file = new File("documenti",
                                nome + "." + tipo[0]);

                            if (file.exists() && file.isFile()) {
                                fileScelto = file;
                                tipoScelto = tipo[1];
                                break;
                            }
                        }
                    }

                    if (fileScelto != null) {
                        break;
                    }
                }
            }

            
            if (fileScelto == null) {

                boolean esisteAltroFormato = false;

                for (String[] tipo : TIPI) {

                    File file = new File("documenti",
                        nome + "." + tipo[0]);

                    if (file.exists() && file.isFile()) {
                        esisteAltroFormato = true;
                        break;
                    }
                }

                if (esisteAltroFormato) {
                    inviaErrore(out, 406, "Not Acceptable");
                } else {
                    inviaErrore(out, 404, "Not Found");
                }

                socket.close();
                return;
            }

            
            byte[] dati = Files.readAllBytes(fileScelto.toPath());

            inviaRisposta(out, 200, "OK", tipoScelto, dati);

            socket.close();

        } catch (IOException e) {
            System.out.println("Errore di comunicazione: " + e.getMessage());
        }
    }

    
    private boolean contieneQualsiasiTipo(String accept) {

        String[] tipi = accept.split(",");

        for (String tipo : tipi) {

            String mime = tipo.split(";")[0].trim();

            if (mime.equals("*/*")) {
                return true;
            }
        }

        return false;
    }

    
    private void inviaRiga(OutputStream out, String riga)
            throws IOException {

        out.write((riga + "\r\n").getBytes(StandardCharsets.UTF_8));
    }

    
    private void inviaRisposta(OutputStream out, int codice,
            String motivo, String tipo, byte[] corpo) throws IOException {

        inviaRiga(out, VERSIONE + " " + codice + " " + motivo);
        inviaRiga(out, "Content-Type: " + tipo);
        inviaRiga(out, "Content-Length: " + corpo.length);
        inviaRiga(out, "Connection: close");

        
        inviaRiga(out, "");

        
        out.write(corpo);
        out.flush();

        System.out.println("Risposta: " + codice);
    }

    
    private void inviaErrore(OutputStream out, int codice, String motivo)
            throws IOException {

        String messaggio = codice + " " + motivo;

        byte[] corpo = messaggio.getBytes(StandardCharsets.UTF_8);

        inviaRisposta(out, codice, motivo,
            "text/plain; charset=utf-8", corpo);
    }
}