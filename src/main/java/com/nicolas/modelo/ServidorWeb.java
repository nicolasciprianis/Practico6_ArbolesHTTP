package com.nicolas.modelo;

import org.apache.logging.log4j.*;

import java.beans.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

public class ServidorWeb implements Runnable, PropertyChangeListener {
    private static final Logger logger = LogManager.getRootLogger();
    private final int puerto;
    private EnumStatus status;
    private boolean pararServidor;
    private int clientesAtendidos;
    private final PropertyChangeSupport observador;
    private Thread threadServidor;
    private int nroBytesSalida;
    private  int nroBytesEntrada;

    public ServidorWeb(int puerto) {
        logger.debug("Crea ServidorWeb en puerto {}", puerto);
        this.puerto = puerto;
        this.status = EnumStatus.CREADO;
        this.pararServidor = false;
        this.clientesAtendidos = 0;
        this.nroBytesEntrada = 0;
        this.nroBytesSalida = 0;
        this.observador = new PropertyChangeSupport(this);
    }

    public void anadirObservador(PropertyChangeListener listener) {
        this.observador.addPropertyChangeListener(listener);
    }

    public void setNroBytesSalida(int nroBytesSalida) {
        this.nroBytesSalida = nroBytesSalida;
    }

    public void setNroBytesEntrada(int nroBytesEntrada) {
        this.nroBytesEntrada = nroBytesEntrada;
    }

    public String getInfo() {
        if (this.status == EnumStatus.COMENZADO) {
            return this.status.toString() +
                    "(" + puerto + ") - " +
                    "clientes: " + this.clientesAtendidos +
                    " Bytes Entrantes: " + this.nroBytesEntrada +
                    " Bytes Salientes: " + this.nroBytesSalida;
        }
        return this.status.toString();
    }

    public void comenzar() throws IOException {
        logger.info("Comenzando ServidorWeb, preparando el thread principal");
        threadServidor = new Thread(this);
        threadServidor.start();
    }

    public void pararServidor() {
        this.pararServidor = true;
        if (threadServidor != null && threadServidor.isAlive()) {
            try {
                Socket clt = new Socket("127.0.0.1", puerto);
                try (BufferedWriter writer =
                             new BufferedWriter(
                                     new OutputStreamWriter(clt.getOutputStream(), StandardCharsets.UTF_8))) {
                    writer.write("GET / HTTP/1.1\r\n");
                }
                clt.close();
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
        this.status = EnumStatus.PARADO;
        observador.firePropertyChange("SERVIDOR", true, false);
    }

    @Override
    public void run() {
        this.status = EnumStatus.COMENZADO;
        logger.info("Servidor web escuchando en puerto {}", puerto);
        observador.firePropertyChange("SERVIDOR", true, false);

        ServerSocket srv =  null;
        try {
            srv = new ServerSocket(puerto);
        } catch (IOException e) {
            logger.error("Error al abrir puerto", e);
            return;
        }
        while(!pararServidor) {

            Socket cliente = null;
            try {
                cliente = srv.accept();
                int valorAntiguo = clientesAtendidos;
                int valorNuevo = valorAntiguo + 1;
                clientesAtendidos =  valorNuevo;
                observador.firePropertyChange("CLIENTE", valorAntiguo, valorNuevo);

                ProtocoloWeb protocolo = new ProtocoloWeb(cliente);
                protocolo.addObserver(this);
                Thread threadProtocolo = new Thread(protocolo);
                threadProtocolo.start();
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
        try {
            srv.close();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public EnumStatus getStatus() {
        return status;
    }

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        if (evt.getPropertyName().equals("ENTRADA")) {
            int bytesEntrantes = (int)evt.getNewValue();
            nroBytesEntrada += bytesEntrantes;
        }
        if (evt.getPropertyName().equals("SALIDA")) {
            int bytesSalientes = (int)evt.getNewValue();
            nroBytesSalida += bytesSalientes;
        }
        this.observador.firePropertyChange("CLIENTE", true, false);
    }
}