// El icono de Reswitch (idea C: un interruptor encendido con una onda dentro) y todos los archivos que salen de él.
// Es la única fuente del dibujo: para cambiar el icono se cambia aquí y se vuelve a lanzar.
//
//   java tools/iconos/GenerarIconos.java                    escribe los iconos de la app y de la extensión
//   java tools/iconos/GenerarIconos.java <carpeta>          solo deja en <carpeta> una hoja con todos a tamaño real
//   java tools/iconos/GenerarIconos.java --salida <carpeta> los escribe en <carpeta>, con las mismas rutas (lo usa el check)
//
// Se lanza desde la raíz del repositorio, con el Java 21 del proyecto (no necesita nada más).

import java.awt.*;
import java.awt.font.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.AttributedString;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

public class GenerarIconos {

    static final Color FONDO = new Color(0x0E0E12);
    static final Color FONDO_CARTEL = new Color(0x0B0B0F);
    static final Color PISTA = new Color(0x2B2B35);
    static final Color ONDA = new Color(0xF2F2F5);
    static final Color BOTON = new Color(0xA66BFF);

    record Pieza(Shape forma, Color color) {}

    // ---------- El dibujo ----------

    /** El dibujo en la rejilla de 108 del icono adaptable de Android, tal como se eligió en Design. */
    static List<Pieza> dibujo() {
        List<Pieza> p = new ArrayList<>();
        p.add(new Pieza(new RoundRectangle2D.Double(16, 35, 76, 38, 38, 38), PISTA));
        int[] x = {27, 34, 41, 48, 55};
        int[] alto = {8, 18, 24, 14, 6};
        for (int i = 0; i < x.length; i++) {
            p.add(new Pieza(new RoundRectangle2D.Double(x[i], 54 - alto[i] / 2.0, 4, alto[i], 4, 4), ONDA));
        }
        p.add(new Pieza(new Ellipse2D.Double(73 - 14, 54 - 14, 28, 28), BOTON));
        return p;
    }

    /** El recuadro que ocupa el dibujo sin fondo (para el cartel de la tele y la notificación). */
    static final Rectangle2D RECORTE = new Rectangle2D.Double(14, 33, 80, 42);

    /** Una sola tinta (iconos temáticos de Android 13+ y notificaciones): la pista en contorno para que se vea el botón. */
    static List<Pieza> dibujoMonocromo() {
        List<Pieza> p = new ArrayList<>();
        // El contorno como resta de dos pistas (no con BasicStroke, que no siempre da los mismos números y el check falla).
        Area pista = new Area(new RoundRectangle2D.Double(16, 35, 76, 38, 38, 38));
        pista.subtract(new Area(new RoundRectangle2D.Double(20, 39, 68, 30, 30, 30)));
        p.add(new Pieza(pista, Color.BLACK));
        for (Pieza d : dibujo()) if (d.color() != PISTA) p.add(new Pieza(d.forma(), Color.BLACK));
        return p;
    }

    /** Para 16 y 32 px: menos barras y más gruesas, en la rejilla de píxeles, para que se lea en la barra de Chrome. */
    static List<Pieza> dibujoPequeno(int tam) {
        double u = tam / 16.0;
        List<Pieza> p = new ArrayList<>();
        p.add(new Pieza(new RoundRectangle2D.Double(0, 0, tam, tam, 7 * u, 7 * u), FONDO));
        if (tam >= 32) {
            p.add(new Pieza(new RoundRectangle2D.Double(1 * u, 4 * u, 14 * u, 8 * u, 8 * u, 8 * u), PISTA));
            for (double[] b : new double[][]{{2.5, 7, 2}, {4, 5.5, 5}, {5.5, 5, 6}, {7, 6.5, 3}}) {
                p.add(new Pieza(new RoundRectangle2D.Double(b[0] * u, b[1] * u, u, b[2] * u, u, u), ONDA));
            }
            p.add(new Pieza(new Ellipse2D.Double(8.5 * u, 4.5 * u, 7 * u, 7 * u), BOTON));
        } else {
            // A 16 px, la pista con medio píxel de margen a cada lado para que no toque el borde y se vea entera.
            p.add(new Pieza(new RoundRectangle2D.Double(1.5, 4.5, 13, 7, 7, 7), PISTA));
            for (double[] b : new double[][]{{3, 7, 2}, {5, 5, 6}, {7, 6, 4}}) {
                p.add(new Pieza(new RoundRectangle2D.Double(b[0], b[1], 1, b[2], 1, 1), ONDA));
            }
            p.add(new Pieza(new Ellipse2D.Double(8.5, 5.5, 5, 5), BOTON));
        }
        return p;
    }

    static List<Pieza> mover(List<Pieza> piezas, AffineTransform t) {
        List<Pieza> r = new ArrayList<>();
        for (Pieza p : piezas) r.add(new Pieza(t.createTransformedShape(p.forma()), p.color()));
        return r;
    }

    /**
     * Android solo enseña los 72 del centro de la rejilla de 108 y cada móvil lo recorta con su forma. El dibujo se encoge
     * a 0,8: la pista mide 61 de largo y su punto más lejano queda a 30,4 del centro, dentro del círculo de 66 que no
     * recorta ninguna forma.
     */
    static AffineTransform aZonaVisible() {
        AffineTransform t = AffineTransform.getTranslateInstance(54, 54);
        t.scale(0.8, 0.8);
        t.translate(-54, -54);
        return t;
    }

    /** Lleva el recorte del dibujo a un rectángulo de destino, centrado y sin deformar. */
    static AffineTransform encajar(Rectangle2D origen, double x, double y, double ancho, double alto) {
        double e = Math.min(ancho / origen.getWidth(), alto / origen.getHeight());
        AffineTransform t = AffineTransform.getTranslateInstance(
                x + (ancho - origen.getWidth() * e) / 2, y + (alto - origen.getHeight() * e) / 2);
        t.scale(e, e);
        t.translate(-origen.getX(), -origen.getY());
        return t;
    }

    // ---------- El cartel de la tele y la marca ----------

    static final double ALTO_MARCA = 40;

    /**
     * La marca: el dibujo sin caja (unos 76×40) y al lado «Reswitch» en Inter gruesa y apretada, «Re» en morado, centrados
     * en vertical como una sola pieza. Empieza en x = 0 y ocupa de y = 0 a y = 40; el ancho es el último elemento.
     */
    static List<Pieza> marca(Path raiz, double[] ancho) throws Exception {
        Font inter = Font.createFont(Font.TRUETYPE_FONT, raiz.resolve("tv/app/src/main/res/font/inter_700.ttf").toFile());
        Map<TextAttribute, Object> a = new HashMap<>();
        a.put(TextAttribute.SIZE, 36f);
        a.put(TextAttribute.TRACKING, -1 / 36f);
        a.put(TextAttribute.KERNING, TextAttribute.KERNING_ON);
        AttributedString texto = new AttributedString("Reswitch", a);
        texto.addAttribute(TextAttribute.FONT, inter.deriveFont(a));
        TextLayout capa = new TextLayout(texto.getIterator(), new FontRenderContext(null, true, true));
        Rectangle2D letras = capa.getBounds();
        double corte = capa.getLogicalHighlightShape(0, 2).getBounds2D().getMaxX();
        double alturaR = new TextLayout("R", inter.deriveFont(a), new FontRenderContext(null, true, true)).getBounds().getHeight();

        double anchoDibujo = 76, hueco = 14, medio = ALTO_MARCA / 2;
        List<Pieza> p = new ArrayList<>(mover(dibujo(), encajar(RECORTE, 0, 0, anchoDibujo, ALTO_MARCA)));
        double xTexto = anchoDibujo + hueco - letras.getX();
        Area todo = new Area(capa.getOutline(AffineTransform.getTranslateInstance(xTexto, medio + alturaR / 2)));
        Area re = new Area(todo);
        re.intersect(new Area(new Rectangle2D.Double(0, -100, xTexto + corte, 300)));
        Area resto = new Area(todo);
        resto.subtract(re);
        p.add(new Pieza(re, BOTON));
        p.add(new Pieza(resto, ONDA));
        ancho[0] = anchoDibujo + hueco + letras.getWidth();
        return p;
    }

    /** El cartel del menú de apps de la tele (320×180): fondo liso y la marca en el centro. */
    static List<Pieza> cartel(Path raiz) throws Exception {
        double[] ancho = new double[1];
        List<Pieza> m = marca(raiz, ancho);
        List<Pieza> p = new ArrayList<>();
        p.add(new Pieza(new Rectangle2D.Double(0, 0, 320, 180), FONDO_CARTEL));
        p.addAll(mover(m, AffineTransform.getTranslateInstance((320 - ancho[0]) / 2, 90 - ALTO_MARCA / 2)));
        return p;
    }

    // ---------- Archivos ----------

    static String hex(Color c) {
        return String.format("#%06X", c.getRGB() & 0xFFFFFF);
    }

    static String num(double v) {
        String s = String.format(Locale.ROOT, "%.2f", v);
        s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s.equals("-0") ? "0" : s;
    }

    /** El trazo de una forma, para los dibujos vectoriales de Android y el SVG. */
    static String trazo(Shape s) {
        StringBuilder b = new StringBuilder();
        double[] c = new double[6];
        for (PathIterator it = s.getPathIterator(null); !it.isDone(); it.next()) {
            switch (it.currentSegment(c)) {
                case PathIterator.SEG_MOVETO -> b.append('M').append(num(c[0])).append(',').append(num(c[1]));
                case PathIterator.SEG_LINETO -> b.append('L').append(num(c[0])).append(',').append(num(c[1]));
                case PathIterator.SEG_QUADTO -> b.append('Q').append(num(c[0])).append(',').append(num(c[1]))
                        .append(' ').append(num(c[2])).append(',').append(num(c[3]));
                case PathIterator.SEG_CUBICTO -> b.append('C').append(num(c[0])).append(',').append(num(c[1]))
                        .append(' ').append(num(c[2])).append(',').append(num(c[3]))
                        .append(' ').append(num(c[4])).append(',').append(num(c[5]));
                case PathIterator.SEG_CLOSE -> b.append('Z');
            }
        }
        return b.toString();
    }

    static String vector(List<Pieza> piezas, int ancho, int alto, boolean evenOdd) {
        StringBuilder b = new StringBuilder();
        b.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n");
        b.append("<!-- Generado por tools/iconos/GenerarIconos.java: no se edita a mano. -->\n");
        b.append("<vector xmlns:android=\"http://schemas.android.com/apk/res/android\"\n");
        b.append("    android:width=\"").append(ancho).append("dp\"\n");
        b.append("    android:height=\"").append(alto).append("dp\"\n");
        b.append("    android:viewportWidth=\"").append(ancho).append("\"\n");
        b.append("    android:viewportHeight=\"").append(alto).append("\">\n");
        for (Pieza p : piezas) {
            b.append("    <path\n");
            b.append("        android:fillColor=\"").append(hex(p.color())).append("\"\n");
            if (evenOdd) b.append("        android:fillType=\"evenOdd\"\n");
            b.append("        android:pathData=\"").append(trazo(p.forma())).append("\" />\n");
        }
        b.append("</vector>\n");
        return b.toString();
    }

    static String svg(List<Pieza> piezas, int tam) {
        StringBuilder b = new StringBuilder();
        b.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ").append(tam).append(' ').append(tam).append("\">\n");
        b.append("  <!-- Generado por tools/iconos/GenerarIconos.java: no se edita a mano. -->\n");
        for (Pieza p : piezas) {
            b.append("  <path fill=\"").append(hex(p.color())).append("\" d=\"").append(trazo(p.forma())).append("\"/>\n");
        }
        b.append("</svg>\n");
        return b.toString();
    }

    static BufferedImage pintar(List<Pieza> piezas, int ancho, int alto, AffineTransform t) {
        BufferedImage img = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        if (t != null) g.transform(t);
        for (Pieza p : piezas) {
            g.setColor(p.color());
            g.fill(p.forma());
        }
        g.dispose();
        return img;
    }

    /** El icono entero (fondo redondeado y dibujo), como lo ve quien no recorta: Chrome y Android 7. */
    static List<Pieza> iconoEntero(double radio) {
        List<Pieza> p = new ArrayList<>();
        p.add(new Pieza(new RoundRectangle2D.Double(0, 0, 108, 108, radio * 2, radio * 2), FONDO));
        p.addAll(dibujo());
        return p;
    }

    static BufferedImage iconoPng(int tam, int margen) {
        if (tam <= 32) return pintar(dibujoPequeno(tam), tam, tam, null);
        double e = (tam - 2.0 * margen) / 108;
        AffineTransform t = AffineTransform.getTranslateInstance(margen, margen);
        t.scale(e, e);
        return pintar(iconoEntero(22), tam, tam, t);
    }

    static void escribir(Path archivo, String texto) throws IOException {
        Files.createDirectories(archivo.getParent());
        Files.writeString(archivo, texto, StandardCharsets.UTF_8);
        System.out.println("  " + archivo);
    }

    static void escribir(Path archivo, BufferedImage img) throws IOException {
        Files.createDirectories(archivo.getParent());
        ImageIO.write(img, "png", archivo.toFile());
        System.out.println("  " + archivo);
    }

    public static void main(String[] args) throws Exception {
        Path raiz = Paths.get("").toAbsolutePath();
        Path res = raiz.resolve("tv/app/src/main/res");
        if (!Files.isDirectory(res)) throw new IllegalStateException("Lánzalo desde la raíz del repositorio");
        Path destino = raiz;
        if (args.length == 2 && args[0].equals("--salida")) {
            destino = Paths.get(args[1]).toAbsolutePath();
            res = destino.resolve("tv/app/src/main/res");
        } else if (args.length > 0) {
            escribir(Paths.get(args[0]).resolve("iconos-reswitch.png"), hoja(raiz));
            return;
        }

        // App: icono adaptable (fondo y primer plano), monocromo y notificación.
        escribir(res.resolve("values/ic_launcher_background.xml"), "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                + "<!-- Generado por tools/iconos/GenerarIconos.java: no se edita a mano. -->\n"
                + "<resources>\n    <color name=\"ic_launcher_background\">" + hex(FONDO) + "</color>\n</resources>\n");
        escribir(res.resolve("drawable/ic_launcher_foreground.xml"), vector(mover(dibujo(), aZonaVisible()), 108, 108, false));
        escribir(res.resolve("drawable/ic_launcher_monochrome.xml"), vector(mover(dibujoMonocromo(), aZonaVisible()), 108, 108, false));
        Rectangle2D recorteMono = new Rectangle2D.Double(16, 35, 76, 38);
        List<Pieza> notif = new ArrayList<>();
        for (Pieza p : mover(dibujoMonocromo(), encajar(recorteMono, 1, 1, 22, 22))) notif.add(new Pieza(p.forma(), Color.WHITE));
        escribir(res.resolve("drawable/notification_icon.xml"), vector(notif, 24, 24, false));
        escribir(res.resolve("drawable/tv_banner.xml"), vector(cartel(raiz), 320, 180, false));
        double[] ancho = new double[1];
        List<Pieza> m = marca(raiz, ancho);
        int anchoMarca = (int) Math.ceil(ancho[0]);
        escribir(res.resolve("drawable/marca_reswitch.xml"), vector(m, anchoMarca, (int) ALTO_MARCA, false));
        // Android 7 (sin icono adaptable): el icono entero en cada densidad.
        String[] densidades = {"mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"};
        int[] tamanos = {48, 72, 96, 144, 192};
        for (int i = 0; i < densidades.length; i++) {
            escribir(res.resolve("mipmap-" + densidades[i] + "/ic_launcher.png"), iconoPng(tamanos[i], 0));
        }

        // Extensión de Chrome.
        Path ext = destino.resolve("extension/iconos");
        escribir(ext.resolve("icono.svg"), svg(iconoEntero(22), 108));
        escribir(ext.resolve("icono16.png"), iconoPng(16, 0));
        escribir(ext.resolve("icono32.png"), iconoPng(32, 0));
        escribir(ext.resolve("icono48.png"), iconoPng(48, 0));
        escribir(ext.resolve("icono128.png"), iconoPng(128, 8));
    }

    // ---------- Hoja de muestra ----------

    static BufferedImage hoja(Path raiz) throws Exception {
        int ancho = 1200, alto = 900;
        BufferedImage img = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0x17171D));
        g.fillRect(0, 0, ancho, alto);
        g.setColor(new Color(0xB4B4C0));
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));

        // Móvil: icono adaptable recortado por cada forma, a 144 px (48 dp en un móvil xxhdpi).
        g.drawString("Móvil (48 dp a xxhdpi): redondo, squircle, cuadrado, gota · temático claro y oscuro · notificación", 40, 40);
        int t = 144;
        Shape[] formas = {
                new Ellipse2D.Double(0, 0, t, t),
                new RoundRectangle2D.Double(0, 0, t, t, t * 0.7, t * 0.7),
                new RoundRectangle2D.Double(0, 0, t, t, t * 0.3, t * 0.3),
                gota(t),
        };
        List<Pieza> adaptable = new ArrayList<>();
        adaptable.add(new Pieza(new Rectangle2D.Double(0, 0, 108, 108), FONDO));
        adaptable.addAll(mover(dibujo(), aZonaVisible()));
        AffineTransform verZona = AffineTransform.getScaleInstance(t / 72.0, t / 72.0);
        verZona.translate(-18, -18);
        int x = 40;
        for (Shape f : formas) {
            dibujarRecortado(g, pintar(adaptable, t, t, verZona), f, x, 60);
            x += t + 24;
        }
        Color[][] temas = {{new Color(0xE8DEF8), new Color(0x4A4458)}, {new Color(0x2B2930), new Color(0xD0BCFF)}};
        for (Color[] tema : temas) {
            List<Pieza> mono = new ArrayList<>();
            mono.add(new Pieza(new Rectangle2D.Double(0, 0, 108, 108), tema[0]));
            for (Pieza p : mover(dibujoMonocromo(), aZonaVisible())) mono.add(new Pieza(p.forma(), tema[1]));
            dibujarRecortado(g, pintar(mono, t, t, verZona), formas[0], x, 60);
            x += t + 24;
        }
        List<Pieza> notif = new ArrayList<>();
        for (Pieza p : mover(dibujoMonocromo(), encajar(new Rectangle2D.Double(16, 35, 76, 38), 1, 1, 22, 22))) {
            notif.add(new Pieza(p.forma(), Color.WHITE));
        }
        g.drawImage(pintar(notif, 72, 72, AffineTransform.getScaleInstance(3, 3)), x, 96, null);

        // Tele: el cartel a 2x (la tele lo pinta a xhdpi).
        g.drawString("Tele: cartel del menú de apps (a 2x, como lo pinta la tele)", 40, 250);
        g.drawImage(pintar(cartel(raiz), 640, 360, AffineTransform.getScaleInstance(2, 2)), 40, 270, null);

        // Chrome: barra oscura y clara a tamaño real, y ampliado x6 para ver los píxeles.
        g.drawString("Chrome: 16 · 32 · 48 · 128 a tamaño real, y 16 y 32 ampliados", 720, 250);
        Color[] barras = {new Color(0x35363A), new Color(0xF1F3F4)};
        int y = 270;
        for (Color barra : barras) {
            g.setColor(barra);
            g.fillRoundRect(720, y, 200, 60, 12, 12);
            g.drawImage(iconoPng(16, 0), 740, y + 22, null);
            g.drawImage(iconoPng(32, 0), 776, y + 14, null);
            g.drawImage(iconoPng(48, 0), 828, y + 6, null);
            y += 76;
        }
        g.drawImage(iconoPng(128, 8), 940, 270, null);
        g.drawImage(iconoPng(16, 0), 720, 440, 96, 96, null);
        g.drawImage(iconoPng(32, 0), 836, 440, 192, 192, null);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(iconoPng(16, 0), 720, 660, 96, 96, null);
        g.drawImage(iconoPng(32, 0), 836, 660, 192, 192, null);
        g.setColor(new Color(0xB4B4C0));
        g.drawString("(arriba suavizado; abajo, píxel a píxel)", 720, 880);
        g.dispose();
        return img;
    }

    static Shape gota(int t) {
        Path2D p = new Path2D.Double();
        p.moveTo(t / 2.0, 0);
        p.curveTo(t * 0.776, 0, t, t * 0.224, t, t / 2.0);
        p.curveTo(t, t * 0.776, t * 0.776, t, t / 2.0, t);
        p.lineTo(t * 0.15, t);
        p.quadTo(0, t, 0, t * 0.85);
        p.lineTo(0, t / 2.0);
        p.curveTo(0, t * 0.224, t * 0.224, 0, t / 2.0, 0);
        p.closePath();
        return p;
    }

    static void dibujarRecortado(Graphics2D g, BufferedImage img, Shape forma, int x, int y) {
        BufferedImage m = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D gm = m.createGraphics();
        gm.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        gm.setColor(Color.WHITE);
        gm.fill(forma);
        gm.setComposite(AlphaComposite.SrcIn);
        gm.drawImage(img, 0, 0, null);
        gm.dispose();
        g.drawImage(m, x, y, null);
    }
}
