package com.example.kezou.desktop;

import com.example.kezou.model.AcquiredTrigram;
import com.example.kezou.model.CongenitalTrigram;
import com.example.kezou.model.YinYang;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;

public class CompassView extends JPanel {

    private static final String[] UPPER_NAMES = {"乾", "兑", "离", "震", "巽", "坎", "艮", "坤"};
    private static final String[] LOWER_NAMES = {"离", "坤", "兑", "乾", "坎", "艮", "震", "巽"};
    private static final String[] DIRECTIONS = {"南", "西南", "西", "西北", "北", "东北", "东", "东南"};
    private static final String[] ENGLISH_DIRECTIONS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
    private static final AcquiredTrigram[] LOWER_TRIGRAMS = {
            AcquiredTrigram.LI, AcquiredTrigram.KUN, AcquiredTrigram.DUI,
            AcquiredTrigram.QIAN, AcquiredTrigram.KAN, AcquiredTrigram.GEN,
            AcquiredTrigram.ZHEN, AcquiredTrigram.XUN
    };

    private double upperRotation;
    private double lowerRotation;
    private double heading;
    private double displayedUpper;
    private double displayedLower;
    private double displayedHeading;
    private boolean headingKnown;
    private boolean lowerLocked;
    private boolean lowerKnown = true;
    private boolean english;
    private int activeRing;
    private double lastAngle;
    private double dragged;
    private Runnable listener = () -> {};
    private final Timer timer = new Timer(16, e -> animate());

    public CompassView() {
        setOpaque(false);
        setFocusable(true);
        setPreferredSize(new Dimension(460, 460));

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) return;
                requestFocusInWindow();
                activeRing = hit(e.getX(), e.getY());
                if (activeRing == 2 && lowerLocked) activeRing = 0;
                if (activeRing == 1) upperRotation = displayedUpper;
                if (activeRing == 2) lowerRotation = displayedLower;
                lastAngle = angle(e.getX(), e.getY());
                dragged = 0;
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (activeRing == 0) return;
                double next = angle(e.getX(), e.getY());
                double delta = shortestDelta(lastAngle, next);
                dragged += Math.abs(delta);
                if (activeRing == 1) upperRotation += delta;
                if (activeRing == 2) lowerRotation += delta;
                lastAngle = next;
                startAnimation();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (activeRing == 0) return;
                if (dragged < 3 && hit(e.getX(), e.getY()) == activeRing) {
                    double selected = Math.round((lastAngle - (activeRing == 1
                            ? displayedUpper : displayedLower)) / 45) * 45;
                    if (activeRing == 1) upperRotation = -selected;
                    if (activeRing == 2) lowerRotation = -selected;
                }
                if (activeRing == 1) upperRotation = snapNear(displayedUpper, upperRotation);
                if (activeRing == 2) lowerRotation = snapNear(displayedLower, lowerRotation);
                activeRing = 0;
                changed();
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                int ring = hit(e.getX(), e.getY());
                if (ring == 1) step(1, e.getWheelRotation());
                if (ring == 2 && !lowerLocked) step(2, e.getWheelRotation());
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                int ring = hit(e.getX(), e.getY());
                setCursor(Cursor.getPredefinedCursor(ring == 1 || (ring == 2 && !lowerLocked)
                        ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            }
        };

        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(mouse);

        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("LEFT"), "upperLeft");
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("RIGHT"), "upperRight");
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("UP"), "lowerLeft");
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("DOWN"), "lowerRight");

        key("upperLeft", 1, -1);
        key("upperRight", 1, 1);
        key("lowerLeft", 2, -1);
        key("lowerRight", 2, 1);
    }

    private void key(String name, int ring, int direction) {
        getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                step(ring, direction);
            }
        });
    }

    private void step(int ring, int direction) {
        if (ring == 1) upperRotation += 45.0 * direction;
        if (ring == 2 && !lowerLocked) lowerRotation += 45.0 * direction;
        changed();
    }

    private void changed() {
        startAnimation();
        listener.run();
    }

    public void setSelectionListener(Runnable listener) {
        this.listener = listener;
    }

    private static double normalize(double value) {
        return (value % 360 + 360) % 360;
    }

    private static double shortestDelta(double from, double to) {
        return normalize(to - from + 180) - 180;
    }

    private static double snapNear(double displayed, double rotation) {
        return displayed + shortestDelta(displayed, Math.round(rotation / 45) * 45);
    }

    private static double approach(double current, double target, double damping) {
        double delta = target - current;
        return Math.abs(delta) < 0.12 ? target : current + delta * (1 - Math.exp(-16 / damping));
    }

    private void startAnimation() {
        if (!timer.isRunning()) timer.start();
        repaint();
    }

    private void animate() {
        displayedUpper = approach(displayedUpper, upperRotation, activeRing == 1 ? 36 : 92);
        displayedLower = approach(displayedLower, lowerRotation, activeRing == 2 ? 36 : 92);
        displayedHeading = approach(displayedHeading, heading, 135);
        repaint();

        if (displayedUpper == upperRotation && displayedLower == lowerRotation && displayedHeading == heading) {
            timer.stop();
        }
    }

    private double scale() {
        return Math.max(0.01, Math.min(getWidth(), getHeight()) / 350.0);
    }

    private double angle(int x, int y) {
        return Math.toDegrees(Math.atan2(x - getWidth() / 2.0, getHeight() / 2.0 - y));
    }

    private int hit(int x, int y) {
        double radius = Math.hypot(x - getWidth()/2.0, y - getHeight()/2.0) / scale();
        if (radius >= 116 && radius <= 160) return 1;
        if (radius >= 70 && radius < 116) return 2;
        return 0;
    }

    public CongenitalTrigram getUpperTrigram() {
        return CongenitalTrigram.fromOrder((int) Math.floorMod(Math.round(-upperRotation / 45), 8) + 1);
    }

    public AcquiredTrigram getLowerTrigram() {
        return LOWER_TRIGRAMS[(int) Math.floorMod(Math.round(-lowerRotation / 45), 8)];
    }

    public void setLowerTrigram(AcquiredTrigram trigram) {
        lowerKnown = true;
        for (int i = 0; i < LOWER_TRIGRAMS.length; i++) {
            if (LOWER_TRIGRAMS[i] == trigram) {
                lowerRotation = snapNear(displayedLower, -i * 45);
                startAnimation();
                return;
            }
        }
    }

    public void setLowerLocked(boolean locked) {
        lowerLocked = locked;
        if (locked && activeRing == 2) {
            activeRing = 0;
            lowerRotation = snapNear(displayedLower, lowerRotation);
        }
        repaint();
    }

    public void setLowerKnown(boolean known) {
        lowerKnown = known;
        repaint();
    }

    public void setHeading(double azimuth) {
        headingKnown = Double.isFinite(azimuth);
        if (headingKnown) {
            heading = displayedHeading + shortestDelta(displayedHeading, azimuth);
            startAnimation();
        } else {
            repaint();
        }
    }

    public void setEnglish(boolean english) {
        this.english = english;
        repaint();
    }

    private static Color color(String hex) {
        return Color.decode(hex);
    }

    private static void circle(Graphics2D g, double radius, boolean fill) {
        Ellipse2D shape = new Ellipse2D.Double(-radius, -radius, radius * 2, radius * 2);
        if (fill) g.fill(shape); else g.draw(shape);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.translate(getWidth()/2.0, getHeight()/2.0);
        g.scale(scale(), scale());

        ring(g, 160, 116, displayedUpper, false);
        ring(g, 116, 70, displayedLower, true);
        center(g);

        g.setColor(color("#512A23"));
        g.fill(new Polygon(new int[]{-6,6,0}, new int[]{-171,-171,-162}, 3));
        g.setColor(color("#B59A58"));
        g.setStroke(new BasicStroke(0.8f));
        g.draw(new Polygon(new int[]{-6,6,0}, new int[]{-171,-171,-162}, 3));
        g.dispose();
    }

    private void ring(Graphics2D g, int outer, int inner, double rotation, boolean middle) {
        Color background = color(middle ? "#BDA282" : "#512A23");
        Color foreground = color(middle ? "#38251E" : "#E3D0B1");
        Color border = color(middle ? "#856649" : "#B59A58");

        g.setColor(background);
        circle(g, outer, true);
        for (int i = 0; i < 8; i++) {
            Graphics2D part = (Graphics2D)g.create();
            part.rotate(Math.toRadians(rotation + i*45));
            part.setColor(border);
            part.setStroke(new BasicStroke(0.8f));
            part.rotate(Math.PI / 8);
            part.draw(new Line2D.Double(0,-inner,0,-outer));
            part.rotate(-Math.PI / 8);

            double radius = (outer + inner)/2.0;
            part.setColor(foreground);
            text(part, middle ? LOWER_NAMES[i] : UPPER_NAMES[i], 18, (float)-radius + (middle ? -4 : 1));
            drawTrigram(part, middle ? LOWER_TRIGRAMS[i].toCongenital()
                    : CongenitalTrigram.fromOrder(i+1), (float)-radius + (middle ? 1 : 6));
            if (middle) text(part, (english ? ENGLISH_DIRECTIONS : DIRECTIONS)[i], 9, (float)-radius+19);
            part.dispose();
        }

        g.setColor(border);
        g.setStroke(new BasicStroke(1.2f));
        circle(g, outer - 0.6, false);

        if (!middle) {
            g.setStroke(new BasicStroke(0.5f));
            circle(g, outer-3, false);
        } else if (lowerLocked && !lowerKnown) {
            Area area = new Area(new Ellipse2D.Double(-outer,-outer,outer*2,outer*2));
            area.subtract(new Area(new Ellipse2D.Double(-inner,-inner,inner*2,inner*2)));
            g.setColor(new Color(65, 44, 30, 100));
            g.fill(area);
        }
    }

    private void text(Graphics2D g, String value, int size, float y) {
        g.setFont(getFont().deriveFont((float)size));
        g.drawString(value, -g.getFontMetrics().stringWidth(value)/2f, y);
    }

    private void drawTrigram(Graphics2D g, CongenitalTrigram trigram, float y) {
        g.setStroke(new BasicStroke(2, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        for (int i = 0; i < 3; i++) {
            float lineY = y + (2-i)*4;
            if (trigram.getLine(i) == YinYang.YANG) {
                g.draw(new Line2D.Float(-10,lineY,10,lineY));
            } else {
                g.draw(new Line2D.Float(-10,lineY,-2,lineY));
                g.draw(new Line2D.Float(2,lineY,10,lineY));
            }
        }
    }

    private void center(Graphics2D g) {
        g.setColor(color("#211E1A"));
        circle(g,70,true);
        g.setColor(color("#B59A58"));
        g.setStroke(new BasicStroke(1.5f));
        circle(g,69,false);
        g.setColor(color("#806A3D"));
        g.setStroke(new BasicStroke(0.6f));
        circle(g,56.5,false);

        for (int i = 0; i < 48; i++) {
            Graphics2D tick = (Graphics2D)g.create();
            tick.rotate(Math.toRadians(i*7.5));
            boolean major = i%6 == 0;
            tick.setColor(color(major ? "#C9AB65" : "#8C774C"));
            tick.setStroke(new BasicStroke(major ? 1.4f : 0.8f));
            tick.draw(new Line2D.Double(0,-66,0,major ? -58.5 : -62));
            tick.dispose();
        }

        Graphics2D needle = (Graphics2D)g.create();
        needle.rotate(Math.toRadians(headingKnown ? -displayedHeading : 0));
        needle.setColor(color(headingKnown ? "#D9BB70" : "#8C774C"));
        needle.fill(new Polygon(new int[]{0,-9,9},new int[]{-52,0,0},3));
        needle.setColor(color("#78603B"));
        needle.fill(new Polygon(new int[]{0,-9,9},new int[]{52,0,0},3));
        needle.dispose();

        g.setColor(color("#D9BB70"));
        circle(g,4,true);
        g.setColor(color("#211E1A"));
        circle(g,2,true);
    }

    @Override
    public void removeNotify() {
        timer.stop();
        super.removeNotify();
    }
}
