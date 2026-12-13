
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
                System.out.print("\nInserisci il comando (es. LEGGI /saluto ARCH/1.0): ");
                String comando = tastiera.nextLine().trim();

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

                    System.out.println(stato);

                    
                    String intestazione;

                    while ((intestazione = in.readLine()) != null
                            && !intestazione.isEmpty()) {
                        System.out.println(intestazione);
                    }

                    
                    String[] parti = stato.split("\\s+");

                    if (parti.length >= 2 && parti[0].equals("ARCH/1.0")) {
                        String codice = parti[1];

                        if (codice.length() == 3) {
                            char classe = codice.charAt(0);

                            switch (classe) {
                                case '2':
                                    System.out.println("Operazione riuscita.");
                                    break;

                                case '3':
                                    System.out.println("Reindirizzamento.");
                                    break;

                                case '4':
                                    System.out.println("Errore nella richiesta.");
                                    break;

                                case '5':
                                    System.out.println("Errore del server.");
                                    break;

                                default:
                                    System.out.println("Classe di stato sconosciuta.");
                                    break;
                            }
                        }
                    }

                    
                    System.out.println("Contenuto:");

                    String riga;

                    while ((riga = in.readLine()) != null) {
                        System.out.println(riga);
                    }

                } catch (IOException e) {
                    System.out.println("Errore di rete: " + e.getMessage());
                }
            }
        }
    }
}
