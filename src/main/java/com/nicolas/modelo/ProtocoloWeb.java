package com.nicolas.modelo;

import org.apache.logging.log4j.*;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.beans.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.regex.*;

import static java.net.HttpURLConnection.HTTP_BAD_REQUEST;
import static java.net.HttpURLConnection.HTTP_NOT_FOUND;
import static java.net.HttpURLConnection.HTTP_OK;

/**
 * Atiende un cliente HTTP. Solo se aceptan solicitudes de la forma:
 *   GET /op?q={EXPRESION CODIFICADA} HTTP/1.1
 * Responde con una imagen JPEG que muestra el arbol aritmetico de la
 * expresion y el resultado de evaluarla (abajo a la derecha).
 */
public class ProtocoloWeb implements Runnable {
    private final Socket clt;
    private final OutputStream salida;
    private final InputStream entrada;
    private static Logger logger = LogManager.getRootLogger();
    private static final String REGEX_GET = "^GET\\s/op\\?(q)=(.+)\\sHTTP/1\\.1$";
    private static final String MIME_HTML = "text/html";
    private static final String MIME_JPG = "image/jpeg";
    private static final String COMANDO_TEXTO = "q";
    private PropertyChangeSupport observado;

    public ProtocoloWeb(Socket cliente) throws IOException {
        logger.info("Construyendo ProtocoloWeb");
        this.clt = cliente;
        this.salida = clt.getOutputStream();
        this.entrada = clt.getInputStream();
        this.observado = new PropertyChangeSupport(this);
        logger.info("ProtocoloWeb creados los canales de entrada y salida");
    }

    @Override
    public void run() {
        logger.info("ProtocoloWeb run");
        // Lee toda la entrada en un string y la analiza para poder dar la respuesta
        BufferedReader in = new BufferedReader(
                new InputStreamReader(entrada, StandardCharsets.UTF_8));
        Lista<String> solicitud = new Lista<>();
        try {
            while (in.ready()) {
                solicitud.adicionar(in.readLine());
            }
            int nroBytes = calcularBytesEntrada(solicitud);
            this.observado.firePropertyChange("ENTRADA", 0, nroBytes);
            if (solicitud.tamano() == 0) {
                logger.warn("Solicitud vacia, no hace nada");
                return;
            }
            logger.info("ProtocoloWeb solicitud recibida: " + solicitud.toString());

            String comandoGet = solicitud.obtener(1);
            Pattern pattern = Pattern.compile(REGEX_GET);
            Matcher matcher = pattern.matcher(comandoGet);
            if (matcher.find()) {
                String comando = matcher.group(1);
                String expresion = decodificarUrl(matcher.group(2));
                logger.info("La expresion es: " + expresion);

                if (comando.equals(COMANDO_TEXTO)) {
                    responderComandoTexto(expresion);
                }
                logger.info("Respondio de acuerdo al comando");
            } else {
                responderComandoNoConocido(comandoGet);
            }

        } catch (IOException e) {
            logger.error("ProtocoloWeb error al leer la solicitud", e);
        } finally {
            cerrar();
        }
        logger.info("ProtocoloWeb finalizado");
    }

    private int calcularBytesEntrada(Lista<String> solicitud) {
        int resultado = 0;
        for (String linea : solicitud) {
            resultado += linea.length();
        }
        return resultado;
    }

    private void responderComandoNoConocido(String comandoGet) {
        String html = crearError(comandoGet);
        String encabezado =
                crearEncabezado(HTTP_NOT_FOUND, "Not found", MIME_HTML, html.length());
        int nroBytes = html.length() + encabezado.length();
        enviar(encabezado, html.getBytes(StandardCharsets.UTF_8));
        this.observado.firePropertyChange("SALIDA", 0, nroBytes);
    }

    private String crearEncabezado(int code, String msg, String mime, int bytes) {
        return "HTTP/1.1 " + code + " " + msg + "\r\n" +
                "Content-Type: " + mime + "; charset=UTF-8\r\n" +
                "Content-Length: " + bytes + "\r\n" +
                "Connection: close\r\n" +
                "\r\n"; // Linea en blanco obligatoria
    }

    private String crearError(String comandoGet) {
        return "<html><body><h1>Error 404</h1><p>No se conoce ese comando</p></body></html>";
    }

    private void enviar(String encabezado, byte[] contents) {
        try {
            salida.write(encabezado.getBytes(StandardCharsets.UTF_8));
            salida.write(contents);
            salida.flush();
            salida.close();
        } catch (IOException e) {
            logger.error("No puede escribir en la salida", e);
        }
    }

    /**
     * Unico comando soportado: parsea la expresion, construye el arbol,
     * lo evalua y responde con la imagen JPEG del arbol + resultado.
     * Si la expresion no es valida responde con un error 400 en HTML.
     */
    private void responderComandoTexto(String expresion) {
        logger.info("ProtocoloWeb responderComandoTexto - construyendo arbol e imagen");
        try {
            ArbolExpresion.NodoArbol raiz = ArbolExpresion.parsear(expresion);
            double resultado = raiz.evaluar();
            logger.info("Expresion evaluada: " + expresion + " = " + resultado);

            byte[] img = crearImagenArbol(raiz, resultado, expresion);
            String encabezado = crearEncabezado(HTTP_OK, "Ok", MIME_JPG, img.length);
            int nroBytes = encabezado.length() + img.length;
            enviar(encabezado, img);
            this.observado.firePropertyChange("SALIDA", 0, nroBytes);

        } catch (ArbolExpresion.ExpresionInvalidaException | ArithmeticException | NumberFormatException e) {
            logger.warn("Expresion invalida recibida ('" + expresion + "'): " + e.getMessage());
            responderExpresionInvalida(expresion, e.getMessage());
        }
    }

    private byte[] crearImagenArbol(ArbolExpresion.NodoArbol raiz, double resultado, String expresion) {
        try {
            BufferedImage image = ArbolExpresion.dibujar(raiz, resultado, expresion);

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(image, "jpg", baos);
            return baos.toByteArray();
        } catch (Exception e) {
            logger.error("No pudo crear la imagen del arbol", e);
            return crearImagenErrorGenerico();
        }
    }

    private void responderExpresionInvalida(String expresion, String motivo) {
        try {
            BufferedImage image = new BufferedImage(420, 160, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2d = image.createGraphics();
            g2d.setColor(Color.WHITE);
            g2d.fillRect(0, 0, 420, 160);
            g2d.setColor(Color.RED);
            g2d.setFont(new Font("SansSerif", Font.BOLD, 16));
            g2d.drawString("Expresion invalida:", 20, 30);
            g2d.setFont(new Font("SansSerif", Font.PLAIN, 14));
            g2d.setColor(Color.BLACK);
            g2d.drawString(recortar(expresion, 45), 20, 60);
            if (motivo != null) {
                g2d.drawString(recortar(motivo, 50), 20, 90);
            }
            g2d.dispose();

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(image, "jpg", baos);
            byte[] img = baos.toByteArray();

            String encabezado = crearEncabezado(HTTP_BAD_REQUEST, "Bad Request", MIME_JPG, img.length);
            int nroBytes = encabezado.length() + img.length;
            enviar(encabezado, img);
            this.observado.firePropertyChange("SALIDA", 0, nroBytes);
        } catch (Exception e) {
            logger.error("No pudo crear la imagen de error", e);
        }
    }

    private byte[] crearImagenErrorGenerico() {
        try {
            BufferedImage image = new BufferedImage(300, 100, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2d = image.createGraphics();
            g2d.setColor(Color.WHITE);
            g2d.fillRect(0, 0, 300, 100);
            g2d.setColor(Color.RED);
            g2d.drawString("Error interno al generar la imagen", 10, 50);
            g2d.dispose();
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(image, "jpg", baos);
            return baos.toByteArray();
        } catch (Exception e) {
            return new byte[0];
        }
    }

    private String recortar(String texto, int maxCaracteres) {
        if (texto == null) return "";
        return texto.length() <= maxCaracteres ? texto : texto.substring(0, maxCaracteres) + "...";
    }

    private String decodificarUrl(String encoded) {
        return URLDecoder.decode(encoded, StandardCharsets.UTF_8);
    }

    private void cerrar() {
        logger.info("ProtocoloWeb cerrando socket");
        if (clt != null) {
            try {
                clt.close();
            } catch (IOException e) {
                logger.error("ProtocoloWeb error al cerrar la socket", e);
            }
        }
    }

    public void addObserver(PropertyChangeListener listener) {
        this.observado.addPropertyChangeListener(listener);
    }
}