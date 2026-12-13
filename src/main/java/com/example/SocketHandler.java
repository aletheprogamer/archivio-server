
package com.example;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

public class SocketHandler {

    public static void main(String[] args) {
        try (Scanner tastiera = new Scanner(System.in)) {

            while (true) {
                System.out.print("\nInserisci il comando: ");
                String comando = tastiera.nextLine().trim();

                if (comando.isEmpty()) {
                    System.out.println("ERR SYNTAX");
                    continue;
                }

                try (
                    Socket socket = new Socket("localhost", 3000);
                    BufferedReader in = new BufferedReader(
                        new InputStreamReader(
                            socket.getInputStream(), StandardCharsets.UTF_8));
                    PrintWriter out = new PrintWriter(
                        new OutputStreamWriter(
                            socket.getOutputStream(), StandardCharsets.UTF_8), true)
                ) {
                    out.println(comando);

                    String stato = in.readLine();

                    if (stato == null) {
                        System.out.println("Il server ha chiuso la connessione.");
                        continue;
                    }

                    if ("OK FILE".equals(stato)) {
                        System.out.println(stato);

                        String intestazione;

                        while ((intestazione = in.readLine()) != null
                                && !intestazione.isEmpty()) {
                            System.out.println(intestazione);
                        }

                        System.out.println("Contenuto:");

                        String riga;

                        while ((riga = in.readLine()) != null) {
                            System.out.println(riga);
                        }

                    } else {
                        in.readLine();
                        stampaMessaggioErrore(stato);
                    }

                } catch (IOException e) {
                    System.out.println("Errore di rete con il server: "
                            + e.getMessage());
                }
            }
        }
    }

    private static void stampaMessaggioErrore(String codice) {
        switch (codice) {
            case "ERR SYNTAX":
                System.out.println("ERR SYNTAX");
                break;

            case "ERR UNKNOWNCMD":
                System.out.println("ERR UNKNOWNCMD");
                break;

            case "ERR NOTFOUND":
                System.out.println("ERR NOTFOUND");
                break;

            case "ERR READ":
                System.out.println("ERR READ");
                break;

            default:
                System.out.println("Errore imprevisto: " + codice);
                break;
        }
    }
}
