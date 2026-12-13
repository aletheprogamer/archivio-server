
package com.example;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class Main {
    public static void main(String[] args) {
        try (ServerSocket ss = new ServerSocket(3000)) {
            System.out.println("Server avviato sulla porta 3000");

            while (true) {
                try {
                    Socket s = ss.accept();
                    MioThread t = new MioThread(s);
                    t.start();
                } catch (IOException e) {
                    System.out.println("Errore durante la connessione: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            System.out.println("Impossibile avviare il server: " + e.getMessage());
        }
    }
}
