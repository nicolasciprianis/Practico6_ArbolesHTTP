package com.nicolas.modelo;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;

/**
 * Todo lo relacionado al arbol de expresion aritmetica en un solo lugar:
 * construccion (parser), evaluacion y dibujo como imagen.
 * <p>
 * Uso tipico:
 * <pre>
 *   NodoArbol raiz = ArbolExpresion.parsear("4+7");
 *   double resultado = raiz.evaluar();
 *   BufferedImage img = ArbolExpresion.dibujar(raiz, resultado, "4+7");
 * </pre>
 */
public class ArbolExpresion {

    // ===================== PARSER (descenso recursivo) =====================
    //
    // Gramatica (de menor a mayor precedencia):
    //   expresion := termino (('+' | '-') termino)*
    //   termino   := factor (('*' | '/') factor)*
    //   factor    := numero | '(' expresion ')' | '-' factor
    //   numero    := digitos ('.' digitos)?

    /**
     * Parsea una expresion aritmetica en texto y devuelve la raiz del arbol resultante.
     *
     * @throws ExpresionInvalidaException si la expresion no es aritmeticamente valida
     */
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

    /**
     * Genera la imagen del arbol con el resultado de la evaluacion abajo a la derecha.
     */
    public static BufferedImage dibujar(NodoArbol raiz, double resultado, String expresionOriginal) {
        return new Dibujador(raiz, resultado, expresionOriginal).dibujar();
    }

    /** Implementacion privada del parser, no se usa fuera de esta clase. */
    private static class Parser {
        private final String texto;
        private int pos;

        private Parser(String texto) {
            // Quitamos espacios para simplificar el analisis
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

            // Signo negativo unario: -5, -(2+3)
            if (actual() == '-') {
                pos++;
                NodoArbol hijo = factor();
                // Lo modelamos como 0 - hijo para reusar NodoOperador sin nodo unario aparte
                return new NodoOperador('-', new NodoNumero(0), hijo);
            }

            if (actual() == '(') {
                pos++;
                NodoArbol nodo = expresion();
                if (pos >= texto.length() || actual() != ')') {
                    throw new ExpresionInvalidaException("Falta un parentesis de cierre ')'");
                }
                pos++; // consumir ')'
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

    // ===================== NODOS DEL ARBOL =====================

    /**
     * Nodo base del arbol de expresion aritmetica.
     * Un nodo puede ser una hoja (NodoNumero) o un nodo interno (NodoOperador)
     * con dos hijos (izquierdo y derecho).
     */
    public abstract static class NodoArbol {
        /** Evalua el subarbol que comienza en este nodo y devuelve el resultado numerico. */
        public abstract double evaluar();

        /** Texto a mostrar dentro del nodo cuando se dibuja el arbol (numero u operador). */
        public abstract String getEtiqueta();

        /** Altura del subarbol (1 para una hoja). Sirve para calcular el layout del dibujo. */
        public abstract int altura();

        /** Cantidad de hojas (numeros) del subarbol. Sirve para calcular el ancho del dibujo. */
        public abstract int cantidadHojas();
    }

    /** Nodo hoja del arbol de expresion: representa un numero literal. */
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
            // Si el numero es entero lo mostramos sin decimales (4 en vez de 4.0)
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

    /**
     * Nodo interno del arbol de expresion: representa un operador binario
     * (+, -, *, /) con un hijo izquierdo y uno derecho.
     */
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

    /** Se lanza cuando el texto recibido no es una expresion aritmetica valida. */
    public static class ExpresionInvalidaException extends RuntimeException {
        public ExpresionInvalidaException(String mensaje) {
            super(mensaje);
        }
    }

    // ===================== DIBUJADOR =====================

    /**
     * Dibuja un NodoArbol como una imagen: cada nodo es un circulo con su
     * etiqueta (numero u operador) adentro, conectado a sus hijos con lineas.
     * El resultado de evaluar la expresion se escribe abajo a la derecha.
     */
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

        // Posiciones (centro) de cada nodo, calculadas antes de dibujar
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
            int alto = MARGEN * 2 + niveles * ESPACIO_VERTICAL + 60; // +60 para titulo y resultado

            ancho = Math.max(ancho, 420);
            alto = Math.max(alto, 260);

            BufferedImage imagen = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2d = imagen.createGraphics();
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            // Fondo
            g2d.setColor(COLOR_FONDO);
            g2d.fillRect(0, 0, ancho, alto);

            // Titulo con la expresion original (arriba)
            g2d.setColor(COLOR_TEXTO);
            g2d.setFont(new Font("SansSerif", Font.BOLD, 16));
            String titulo = "Expresion: " + expresionOriginal;
            g2d.drawString(recortarSiEsNecesario(g2d, titulo, ancho - 2 * MARGEN), MARGEN, 22);

            // Calcular posiciones (x,y) de cada nodo y dibujarlo
            int yRaiz = MARGEN + 40;
            siguienteX = MARGEN + ESPACIO_HORIZONTAL / 2;
            asignarYDibujar(g2d, raiz, yRaiz);

            // Resultado abajo a la derecha
            dibujarResultado(g2d, ancho, alto);

            g2d.dispose();
            return imagen;
        }

        /**
         * Recorre el subarbol en post-orden para las hojas (asignando X de izquierda a
         * derecha) y dibuja cada nodo junto con la linea hacia su padre.
         * Devuelve la coordenada X asignada a este nodo (centro).
         */
        private int asignarYDibujar(Graphics2D g2d, NodoArbol nodo, int y) {
            int x;
            if (nodo instanceof NodoOperador op) {
                int yHijos = y + ESPACIO_VERTICAL;
                int xIzq = asignarYDibujar(g2d, op.getIzquierdo(), yHijos);
                int xDer = asignarYDibujar(g2d, op.getDerecho(), yHijos);
                x = (xIzq + xDer) / 2;

                // Lineas hacia los hijos, recortadas en los bordes de los circulos
                // para que el circulo quede siempre por encima de la linea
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

        /**
         * Dibuja la linea entre dos nodos (centro a centro) pero recortada en
         * ambos extremos para que se detenga justo en el borde de cada circulo,
         * en vez de llegar hasta el centro. Asi la linea siempre queda detras
         * (y no asomando por encima) del circulo que se dibuja despues.
         */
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

            // Fondo resaltado para que se note el resultado (recuadro en blanco y negro)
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
            // Redondeamos a 4 decimales para que no se vea un numero interminable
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