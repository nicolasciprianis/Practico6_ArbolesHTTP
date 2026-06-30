package com.nicolas.vista;

import com.nicolas.modelo.*;
import org.apache.logging.log4j.*;

import javax.swing.*;
import java.awt.*;
import java.beans.*;
import java.io.IOException;

public class FrameServidor extends JFrame implements PropertyChangeListener {
    private static final Logger logger = LogManager.getRootLogger();
    private static final int PUERTO = 9999;
    private final ServidorWeb servidor;
    private final JButton btnIniciarServidor;
    private final JButton btnPararServidor;
    private final JLabel lblStatusServidor;

    public FrameServidor() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setTitle("Servidor Web");

        this.servidor = new ServidorWeb(PUERTO);
        this.servidor.anadirObservador(this);

        getContentPane().setLayout(new BorderLayout(5, 5));

        btnIniciarServidor = new JButton("Iniciar Servidor");
        btnIniciarServidor.addActionListener(e -> btnIniciarServidorClicked());
        btnIniciarServidor.setFont(btnIniciarServidor.getFont().deriveFont(14.0f));
        getContentPane().add(btnIniciarServidor, BorderLayout.WEST);

        btnPararServidor = new JButton("Parar Servidor");
        btnPararServidor.addActionListener(e -> btnPararServidorClicked());
        btnPararServidor.setFont(btnPararServidor.getFont().deriveFont(14.0f));
        getContentPane().add(btnPararServidor, BorderLayout.EAST);

        lblStatusServidor = new JLabel(servidor.getInfo());
        lblStatusServidor.setFont(lblStatusServidor.getFont().deriveFont(14.0f));
        getContentPane().add(lblStatusServidor, BorderLayout.SOUTH);

        pack();
        setLocationRelativeTo(null);
        setVisible(true);
        logger.info("Aplicacion iniciada");
    }

    private void btnPararServidorClicked() {
        if (servidor.getStatus() != EnumStatus.COMENZADO) {
            logger.info("Servidor ya esta parado");
            return;
        }

        servidor.pararServidor();
        logger.info("Servidor parado");
    }

    private void btnIniciarServidorClicked() {
        if (servidor.getStatus() == EnumStatus.COMENZADO) {
            logger.info("Servidor ya esta iniciado, no hace nada");
            return;
        }
        try {
            servidor.comenzar();
            logger.info("Servidor ya esta iniciado");
        } catch (IOException e) {
            logger.error("Error al iniciar", e);
            JOptionPane.showMessageDialog(this,
                    "Error al iniciar Servidor",
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        lblStatusServidor.setText(servidor.getInfo());
    }   

    public static void main(String[] args) {
        SwingUtilities.invokeLater(FrameServidor::new);
    }
}