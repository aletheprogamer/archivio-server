
package com.example;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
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

            while (true) {

                String riga = in.readLine();

                if (riga == null) {
                    socket.close();
                    return;
                }

                if (riga.isEmpty()) {
                    System.out.println();
                    break;
                }

                System.out.println("Intestazione: " + riga);

                int posizione = riga.indexOf(':');

                if (posizione <= 0) {
                    intestazioneErrata = true;
                } else {
                    String nomeIntestazione = riga.substring(0, posizione)
                        .trim().toLowerCase(Locale.ROOT);

                    String valore = riga.substring(posizione + 1).trim();

                    intestazioni.put(nomeIntestazione, valore);
                }
            }

            if (intestazioneErrata) {
                inviaErrore(out, 400, "Bad Request");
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

            if (!comando.equals("GET")
                    && !comando.equals("HEAD")
                    && !comando.equals("PUT")) {

                inviaErrore(out, 501, "Not Implemented");
                socket.close();
                return;
            }

            String[] segmenti = risorsa.split("/", -1);

            boolean nomeNonValido = false;

            for (int i = 1; i < segmenti.length; i++) {

                if (segmenti[i].isEmpty()
                        || segmenti[i].contains(".")
                        || segmenti[i].contains("\\")) {

                    nomeNonValido = true;
                    break;
                }
            }

            if (nomeNonValido) {
                inviaErrore(out, 400, "Bad Request");
                socket.close();
                return;
            }

            String nome = risorsa.substring(1);

            if (comando.equals("PUT")) {

                String lunghezzaTesto = intestazioni.get("content-length");
                String contentType = intestazioni.get("content-type");

                if (lunghezzaTesto == null) {
                    inviaErrore(out, 411, "Length Required");
                    socket.close();
                    return;
                }

                if (contentType == null || contentType.isEmpty()) {
                    inviaErrore(out, 400, "Bad Request");
                    socket.close();
                    return;
                }

                int lunghezza;

                try {
                    lunghezza = Integer.parseInt(lunghezzaTesto);

                    if (lunghezza < 0) {
                        inviaErrore(out, 400, "Bad Request");
                        socket.close();
                        return;
                    }

                } catch (NumberFormatException e) {
                    inviaErrore(out, 400, "Bad Request");
                    socket.close();
                    return;
                }

                String estensione = null;

                String mimeRicevuto = contentType.split(";")[0]
                    .trim().toLowerCase(Locale.ROOT);

                for (String[] tipo : TIPI) {

                    String mimeServer = tipo[1].split(";")[0]
                        .trim().toLowerCase(Locale.ROOT);

                    if (mimeRicevuto.equals(mimeServer)) {
                        estensione = tipo[0];
                        break;
                    }
                }

                if (estensione == null) {
                    inviaErrore(out, 415, "Unsupported Media Type");
                    socket.close();
                    return;
                }

                StringBuilder corpo = new StringBuilder();
                int byteLetti = 0;

                while (byteLetti < lunghezza) {

                    int c = in.read();

                    if (c == -1) {
                        break;
                    }

                    corpo.append((char) c);

                    byteLetti += String.valueOf((char) c)
                        .getBytes(StandardCharsets.UTF_8).length;
                }

                if (byteLetti < lunghezza) {
                    inviaErrore(out, 400, "Bad Request");
                    socket.close();
                    return;
                }

                File file = new File("documenti",
                    nome + "." + estensione);

                File cartella = file.getParentFile();

                if (cartella == null || !cartella.exists()
                        || !cartella.isDirectory()) {

                    inviaErrore(out, 404, "Not Found");
                    socket.close();
                    return;
                }

                boolean esisteva = file.exists() && file.isFile();

                try {
                    byte[] dati = corpo.toString()
                        .getBytes(StandardCharsets.UTF_8);

                    Files.write(file.toPath(), dati);

                } catch (IOException e) {
                    inviaErrore(out, 500, "Internal Server Error");
                    socket.close();
                    return;
                }

                if (esisteva) {
                    inviaRisposta(out, 200, "OK",
                        "text/plain; charset=utf-8",
                        new byte[0]);
                } else {
                    inviaRisposta(out, 201, "Created",
                        "text/plain; charset=utf-8",
                        new byte[0]);
                }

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

            String dataModifica = dataUltimaModifica(fileScelto);

            String dataRichiesta = intestazioni.get("if-modified-since");

            if (dataRichiesta != null) {

                try {
                    DateTimeFormatter formato =
                        DateTimeFormatter.RFC_1123_DATE_TIME;

                    Instant richiestaData = ZonedDateTime.parse(
                        dataRichiesta, formato
                    ).toInstant();

                    boolean nonModificato =
                        fileScelto.lastModified() / 1000
                        <= richiestaData.getEpochSecond();

                    if (nonModificato) {

                        inviaRisposta(out, 304, "Not Modified",
                            tipoScelto, 0, new byte[0], false,
                            dataModifica);

                        socket.close();
                        return;
                    }

                } catch (DateTimeParseException e) {
        
                }
            }

            if (comando.equals("HEAD")) {

                inviaRisposta(out, 200, "OK", tipoScelto,
                    fileScelto.length(), new byte[0], false,
                    dataModifica);

                socket.close();
                return;
            }

            byte[] dati;

            try {
                dati = Files.readAllBytes(fileScelto.toPath());
            } catch (IOException e) {
                inviaErrore(out, 500, "Internal Server Error");
                socket.close();
                return;
            }

            inviaRisposta(out, 200, "OK", tipoScelto,
                dati.length, dati, true, dataModifica);

            socket.close();

        } catch (IOException e) {
            System.out.println("Errore di comunicazione: " + e.getMessage());
        }
    }

    private boolean contieneQualsiasiTipo(String accept) {

        String[] tipi = accept.split(",");

        for (String tipo : tipi) {

            String mime = tipo.split(";")[0]
                .trim().toLowerCase(Locale.ROOT);

            if (mime.equals("*/*")) {
                return true;
            }
        }

        return false;
    }

    private String dataUltimaModifica(File file) {

        DateTimeFormatter formato =
            DateTimeFormatter.RFC_1123_DATE_TIME;

        String data = formato.format(
            Instant.ofEpochMilli(file.lastModified())
                .atZone(ZoneOffset.UTC)
        );

        return data;
    }

    private void inviaRiga(OutputStream out, String riga)
            throws IOException {

        out.write((riga + "\r\n").getBytes(StandardCharsets.UTF_8));
    }

    private void inviaRisposta(OutputStream out, int codice,
            String motivo, String tipo, byte[] corpo) throws IOException {

        inviaRisposta(out, codice, motivo, tipo,
            corpo.length, corpo, true, null);
    }

    private void inviaRisposta(OutputStream out, int codice,
            String motivo, String tipo, long lunghezza,
            byte[] corpo, boolean inviaCorpo,
            String dataModifica) throws IOException {

        inviaRiga(out, VERSIONE + " " + codice + " " + motivo);
        inviaRiga(out, "Content-Type: " + tipo);
        inviaRiga(out, "Content-Length: " + lunghezza);

        if (dataModifica != null) {
            inviaRiga(out, "Last-Modified: " + dataModifica);
        }

        inviaRiga(out, "Connection: close");

        inviaRiga(out, "");

        if (inviaCorpo) {
            out.write(corpo);
        }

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
