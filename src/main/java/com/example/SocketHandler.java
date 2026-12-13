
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
                try (
                    Socket socket = new Socket("localhost", 3000);
                    BufferedReader in = new BufferedReader(
                        new InputStreamReader(
                            socket.getInputStream(), StandardCharsets.UTF_8));
                    PrintWriter out = new PrintWriter(
                        new OutputStreamWriter(
                            socket.getOutputStream(), StandardCharsets.UTF_8), true)
                ) {
                    System.out.print("Riga di richiesta: ");
                    String richiesta = tastiera.nextLine();

                    out.println(richiesta);

                    System.out.println("Inserisci le intestazioni.");
                    System.out.println("Premi Invio su una riga vuota per terminare.");

                    String intestazione;

                    while (true) {
                        intestazione = tastiera.nextLine();
                        out.println(intestazione);

                        if (intestazione.isEmpty()) {
                            break;
                        }
                    }

                    String stato = in.readLine();

                    if (stato == null) {
                        System.out.println(
                                "Il server ha chiuso la connessione senza risposta.");
                        continue;
                    }

                    System.out.println("\n" + stato);

                    
                    String riga;

                    while ((riga = in.readLine()) != null
                            && !riga.isEmpty()) {
                        System.out.println(riga);
                    }

                    
                    String[] parti = stato.split("\\s+");

                    if (parti.length >= 2 && parti[0].equals("ARCH/1.0")
                            && parti[1].length() == 3) {

                        char classe = parti[1].charAt(0);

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

                
                    System.out.println("Contenuto:");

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
