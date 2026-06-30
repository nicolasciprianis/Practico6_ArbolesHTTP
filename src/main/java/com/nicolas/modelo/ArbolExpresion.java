package com.nicolas.modelo;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;


public class ArbolExpresion {

    public static NodoArbol parsear(String expresion) {
        if (expresion == null || expresion.isBlank()) {
            throw new ExpresionInvalidaException("La expresion esta vacia");
        }
        Parser parser = new Parser(expresion);
        NodoArbol raiz = parser.expresion();
        if (parser.pos != parser.texto.length()) {
            throw new ExpresionInvalidaException(
                    "Caracter inesperado en la posicion " + parser.pos +
                            ": '" + parser.texto.charAt(parser.pos) + "'");
        }
        return raiz;
    }


    public static BufferedImage dibujar(NodoArbol raiz, double resultado, String expresionOriginal) {
        return new Dibujador(raiz, resultado, expresionOriginal).dibujar();
    }

    private static class Parser {
        private final String texto;
        private int pos;

        private Parser(String texto) {
            this.texto = texto.replace(" ", "").replace("\t", "");
            this.pos = 0;
        }

        private NodoArbol expresion() {
            NodoArbol nodo = termino();
            while (pos < texto.length() && (actual() == '+' || actual() == '-')) {
                char operador = actual();
                pos++;
                NodoArbol derecho = termino();
                nodo = new NodoOperador(operador, nodo, derecho);
            }
            return nodo;
        }

        private NodoArbol termino() {
            NodoArbol nodo = factor();
            while (pos < texto.length() && (actual() == '*' || actual() == '/')) {
                char operador = actual();
                pos++;
                NodoArbol derecho = factor();
                nodo = new NodoOperador(operador, nodo, derecho);
            }
            return nodo;
        }

        private NodoArbol factor() {
            if (pos >= texto.length()) {
                throw new ExpresionInvalidaException("Fin de expresion inesperado");
            }

            if (actual() == '-') {
                pos++;
                NodoArbol hijo = factor();
                return new NodoOperador('-', new NodoNumero(0), hijo);
            }

            if (actual() == '(') {
                pos++;
                NodoArbol nodo = expresion();
                if (pos >= texto.length() || actual() != ')') {
                    throw new ExpresionInvalidaException("Falta un parentesis de cierre ')'");
                }
                pos++;
                return nodo;
            }

            if (Character.isDigit(actual())) {
                return numero();
            }

            throw new ExpresionInvalidaException(
                    "Caracter inesperado en la posicion " + pos + ": '" + actual() + "'");
        }

        private NodoArbol numero() {
            int inicio = pos;
            while (pos < texto.length() && Character.isDigit(actual())) {
                pos++;
            }
            if (pos < texto.length() && actual() == '.') {
                pos++;
                if (pos >= texto.length() || !Character.isDigit(actual())) {
                    throw new ExpresionInvalidaException("Numero decimal mal formado");
                }
                while (pos < texto.length() && Character.isDigit(actual())) {
                    pos++;
                }
            }
            String numTexto = texto.substring(inicio, pos);
            return new NodoNumero(Double.parseDouble(numTexto));
        }

        private char actual() {
            return texto.charAt(pos);
        }
    }


    public abstract static class NodoArbol {
        public abstract double evaluar();

        public abstract String getEtiqueta();

        public abstract int altura();

        public abstract int cantidadHojas();
    }

    public static class NodoNumero extends NodoArbol {
        private final double valor;

        public NodoNumero(double valor) {
            this.valor = valor;
        }

        @Override
        public double evaluar() {
            return valor;
        }

        @Override
        public String getEtiqueta() {
            if (valor == Math.rint(valor) && !Double.isInfinite(valor)) {
                return String.valueOf((long) valor);
            }
            return String.valueOf(valor);
        }

        @Override
        public int altura() {
            return 1;
        }

        @Override
        public int cantidadHojas() {
            return 1;
        }
    }


    public static class NodoOperador extends NodoArbol {
        private final char operador;
        private final NodoArbol izquierdo;
        private final NodoArbol derecho;

        public NodoOperador(char operador, NodoArbol izquierdo, NodoArbol derecho) {
            this.operador = operador;
            this.izquierdo = izquierdo;
            this.derecho = derecho;
        }

        public NodoArbol getIzquierdo() {
            return izquierdo;
        }

        public NodoArbol getDerecho() {
            return derecho;
        }

        @Override
        public double evaluar() {
            double valIzq = izquierdo.evaluar();
            double valDer = derecho.evaluar();
            switch (operador) {
                case '+': return valIzq + valDer;
                case '-': return valIzq - valDer;
                case '*': return valIzq * valDer;
                case '/':
                    if (valDer == 0) {
                        throw new ArithmeticException("Division por cero");
                    }
                    return valIzq / valDer;
                default:
                    throw new IllegalStateException("Operador desconocido: " + operador);
            }
        }

        @Override
        public String getEtiqueta() {
            return String.valueOf(operador);
        }

        @Override
        public int altura() {
            return 1 + Math.max(izquierdo.altura(), derecho.altura());
        }

        @Override
        public int cantidadHojas() {
            return izquierdo.cantidadHojas() + derecho.cantidadHojas();
        }
    }

    public static class ExpresionInvalidaException extends RuntimeException {
        public ExpresionInvalidaException(String mensaje) {
            super(mensaje);
        }
    }

    private static class Dibujador {
        private static final int RADIO_NODO = 22;
        private static final int ESPACIO_HORIZONTAL = 60; // separacion minima entre hojas
        private static final int ESPACIO_VERTICAL = 70;   // separacion entre niveles
        private static final int MARGEN = 30;

        private static final Color COLOR_FONDO = Color.WHITE;
        private static final Color COLOR_LINEA = new Color(60, 60, 60);
        private static final Color COLOR_NODO_OPERADOR = Color.WHITE;
        private static final Color COLOR_BORDE_OPERADOR = Color.BLACK;
        private static final Color COLOR_NODO_NUMERO = new Color(225, 225, 225);
        private static final Color COLOR_BORDE_NUMERO = new Color(60, 60, 60);
        private static final Color COLOR_TEXTO = Color.BLACK;
        private static final Color COLOR_RESULTADO = Color.BLACK;

        private final NodoArbol raiz;
        private final double resultado;
        private final String expresionOriginal;

        private int siguienteX;

        private Dibujador(NodoArbol raiz, double resultado, String expresionOriginal) {
            this.raiz = raiz;
            this.resultado = resultado;
            this.expresionOriginal = expresionOriginal;
        }

        private BufferedImage dibujar() {
            int hojas = Math.max(1, raiz.cantidadHojas());
            int niveles = Math.max(1, raiz.altura());

            int ancho = MARGEN * 2 + hojas * ESPACIO_HORIZONTAL;
            int alto = MARGEN * 2 + niveles * ESPACIO_VERTICAL + 60;

            ancho = Math.max(ancho, 420);
            alto = Math.max(alto, 260);

            BufferedImage imagen = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2d = imagen.createGraphics();
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            g2d.setColor(COLOR_FONDO);
            g2d.fillRect(0, 0, ancho, alto);

            g2d.setColor(COLOR_TEXTO);
            g2d.setFont(new Font("SansSerif", Font.BOLD, 16));
            String titulo = "Expresion: " + expresionOriginal;
            g2d.drawString(recortarSiEsNecesario(g2d, titulo, ancho - 2 * MARGEN), MARGEN, 22);

            int yRaiz = MARGEN + 40;
            siguienteX = MARGEN + ESPACIO_HORIZONTAL / 2;
            asignarYDibujar(g2d, raiz, yRaiz);

            dibujarResultado(g2d, ancho, alto);

            g2d.dispose();
            return imagen;
        }


        private int asignarYDibujar(Graphics2D g2d, NodoArbol nodo, int y) {
            int x;
            if (nodo instanceof NodoOperador op) {
                int yHijos = y + ESPACIO_VERTICAL;
                int xIzq = asignarYDibujar(g2d, op.getIzquierdo(), yHijos);
                int xDer = asignarYDibujar(g2d, op.getDerecho(), yHijos);
                x = (xIzq + xDer) / 2;


                g2d.setColor(COLOR_LINEA);
                g2d.setStroke(new BasicStroke(2f));
                dibujarLineaEntreCirculos(g2d, x, y, xIzq, yHijos);
                dibujarLineaEntreCirculos(g2d, x, y, xDer, yHijos);

                dibujarNodo(g2d, x, y, op.getEtiqueta(), COLOR_NODO_OPERADOR, COLOR_BORDE_OPERADOR);
            } else {
                x = siguienteX;
                siguienteX += ESPACIO_HORIZONTAL;
                dibujarNodo(g2d, x, y, nodo.getEtiqueta(), COLOR_NODO_NUMERO, COLOR_BORDE_NUMERO);
            }
            return x;
        }


        private void dibujarLineaEntreCirculos(Graphics2D g2d, int x1, int y1, int x2, int y2) {
            double dx = x2 - x1;
            double dy = y2 - y1;
            double distancia = Math.sqrt(dx * dx + dy * dy);
            if (distancia == 0) {
                return;
            }
            double ux = dx / distancia;
            double uy = dy / distancia;

            int xInicio = (int) Math.round(x1 + ux * RADIO_NODO);
            int yInicio = (int) Math.round(y1 + uy * RADIO_NODO);
            int xFin = (int) Math.round(x2 - ux * RADIO_NODO);
            int yFin = (int) Math.round(y2 - uy * RADIO_NODO);

            g2d.drawLine(xInicio, yInicio, xFin, yFin);
        }

        private void dibujarNodo(Graphics2D g2d, int cx, int cy, String etiqueta,
                                 Color colorRelleno, Color colorBorde) {
            Ellipse2D circulo = new Ellipse2D.Double(
                    cx - RADIO_NODO, cy - RADIO_NODO, RADIO_NODO * 2.0, RADIO_NODO * 2.0);

            g2d.setColor(colorRelleno);
            g2d.fill(circulo);
            g2d.setColor(colorBorde);
            g2d.setStroke(new BasicStroke(2f));
            g2d.draw(circulo);

            g2d.setColor(COLOR_TEXTO);
            Font fuente = new Font("SansSerif", Font.BOLD, 15);
            g2d.setFont(fuente);
            FontMetrics fm = g2d.getFontMetrics();
            int anchoTexto = fm.stringWidth(etiqueta);
            int altoTexto = fm.getAscent();
            g2d.drawString(etiqueta, cx - anchoTexto / 2.0f, cy + altoTexto / 2.0f - 2);
        }

        private void dibujarResultado(Graphics2D g2d, int ancho, int alto) {
            String texto = "Resultado = " + formatearResultado(resultado);

            Font fuente = new Font("SansSerif", Font.BOLD, 18);
            g2d.setFont(fuente);
            FontMetrics fm = g2d.getFontMetrics();
            int anchoTexto = fm.stringWidth(texto);

            int x = ancho - anchoTexto - MARGEN;
            int y = alto - MARGEN / 2;

            g2d.setColor(Color.WHITE);
            g2d.fillRoundRect(x - 10, y - fm.getAscent() - 6, anchoTexto + 20, fm.getAscent() + fm.getDescent() + 12, 10, 10);
            g2d.setColor(Color.BLACK);
            g2d.setStroke(new BasicStroke(2f));
            g2d.drawRoundRect(x - 10, y - fm.getAscent() - 6, anchoTexto + 20, fm.getAscent() + fm.getDescent() + 12, 10, 10);

            g2d.setColor(COLOR_RESULTADO);
            g2d.drawString(texto, x, y);
        }

        private String formatearResultado(double valor) {
            if (valor == Math.rint(valor) && !Double.isInfinite(valor)) {
                return String.valueOf((long) valor);
            }
            return String.format("%.4f", valor);
        }

        private String recortarSiEsNecesario(Graphics2D g2d, String texto, int anchoMaximo) {
            FontMetrics fm = g2d.getFontMetrics();
            if (fm.stringWidth(texto) <= anchoMaximo) {
                return texto;
            }
            String recortado = texto;
            while (fm.stringWidth(recortado + "...") > anchoMaximo && recortado.length() > 1) {
                recortado = recortado.substring(0, recortado.length() - 1);
            }
            return recortado + "...";
        }
    }
}