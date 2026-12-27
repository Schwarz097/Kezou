package com.example.kezou.desktop;

import com.example.kezou.calculation.Casting;
import com.example.kezou.direction.Projection;
import com.example.kezou.model.*;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.BasicToggleButtonUI;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Path2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.ArrayList;
import java.util.Random;
import java.util.concurrent.CancellationException;
import java.util.prefs.Preferences;

public class Desktop extends JFrame {

    private static final Color PAPER = Color.decode("#CDB99A");
    private static final Color COVER = Color.decode("#B9A184");
    private static final Color INK = Color.decode("#38251E");
    private static final Color WOOD = Color.decode("#512A23");
    private static final Color GOLD = Color.decode("#B59A58");
    private static final Color LIGHT = Color.decode("#E3D0B1");
    private static final Color LINE = Color.decode("#968064");
    private static final Color MOVING = Color.decode("#973C31");
    private static final Font FONT = chooseFont();

    private final DesktopCityLookup cities;
    private final HexTextLookup texts;
    private final Preferences settings = Preferences.userNodeForPackage(Desktop.class);
    private final CompassView compass = new CompassView();
    private final JPanel root = new JPanel(new CardLayout());
    private boolean english = settings.getBoolean("english", false);
    private boolean remote = true;
    private String page = "home";
    private String resultOrigin = "home";
    private City origin;
    private City target;
    private JTextField heading;
    private JPanel farInputs;
    private JLabel originLabel;
    private JLabel targetLabel;
    private JLabel selected;
    private JLabel status;
    private JButton castButton;
    private JToggleButton farButton;
    private JToggleButton nearButton;
    private Divination lastResult;
    private LocalDateTime lastTime;
    private City lastOrigin;
    private City lastTarget;
    private double lastWorld;
    private double lastHeading;
    private double lastRelative;
    private AcquiredTrigram lastDirection;
    private boolean lastRemote;
    private AcquiredTrigram manualLower = AcquiredTrigram.LI;

    public Desktop(DesktopCityLookup cities, HexTextLookup texts) {
        super("Kezou");
        this.cities = cities;
        this.texts = texts;

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(850, 650));
        setSize(1050, 740);
        setLocationRelativeTo(null);

        try {
            origin = cities.findById(settings.getInt("originCity", -1));
        } catch (Exception ignored) {
        }

        setContentPane(root);
        compass.setFont(FONT);
        compass.setSelectionListener(() -> {
            if (!remote) manualLower = compass.getLowerTrigram();
            updateDirection();
        });
        rebuild("home", "");

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                try {
                    cities.close();
                } catch (Exception ignored) {
                }
            }
        });
    }

    public static void main(String[] args) {
        try {
            DesktopCityLookup cities = new DesktopCityLookup();
            HexTextLookup texts;
            try {
                texts = new HexTextLookup();
            } catch (Exception e) {
                cities.close();
                throw e;
            }
            SwingUtilities.invokeLater(() -> {
                UIManager.put("Label.font", FONT);
                UIManager.put("Button.font", FONT);
                UIManager.put("TextField.font", FONT);
                UIManager.put("List.font", FONT);
                UIManager.put("OptionPane.messageFont", FONT);
                new Desktop(cities, texts).setVisible(true);
            });
        } catch (Exception e) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null,
                    "无法读取 Kezou 数据 / Cannot open Kezou data\n" + e.getMessage(),
                    "Kezou", JOptionPane.ERROR_MESSAGE));
        }
    }

    private static Font chooseFont() {
        for (String name : new String[]{"Microsoft YaHei", "Noto Sans CJK SC", "SimSun",
                "PingFang SC", "WenQuanYi Zen Hei", "Dialog"}) {
            Font font = new Font(name, Font.PLAIN, 15);
            if (font.canDisplayUpTo("乾坤震巽坎离艮兑") < 0) return font;
        }
        return new Font("Dialog", Font.PLAIN, 15);
    }

    private String t(String chinese, String englishText) {
        return english ? englishText : chinese;
    }

    private String trigram(CongenitalTrigram trigram) {
        String[] names = {"乾","兑","离","震","巽","坎","艮","坤"};
        String[] translated = {"Qián","Duì","Lí","Zhèn","Xùn","Kǎn","Gèn","Kūn"};
        int i = trigram.getOrder()-1;
        return english ? names[i]+" · "+translated[i] : names[i];
    }

    private static JPanel column() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }

    private JLabel label(String value, int size) {
        JLabel label = new JLabel(value);
        label.setForeground(INK);
        label.setFont(FONT.deriveFont((float)size));
        return label;
    }

    private JPanel row(Component... components) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 9, 0));
        row.setOpaque(false);
        for (Component c : components) row.add(c);
        return row;
    }

    private JButton button(String title, Runnable action) {
        JButton button = new PaperButton(title);
        button.addActionListener(e -> action.run());
        return button;
    }

    private JButton plaque(String title, Runnable action) {
        JButton button = new Plaque(title);
        button.addActionListener(e -> action.run());
        return button;
    }

    private JPanel top(String back) {
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);

        if (back != null) {
            top.add(button(t("返回", "Back"), () -> go(back)), BorderLayout.WEST);
        }

        top.add(button(t("EN", "中文"), () -> {
            english = !english;
            settings.putBoolean("english", english);
            rebuild(page, heading == null ? "" : heading.getText());
        }), BorderLayout.EAST);

        return top;
    }

    private void go(String next) {
        page = next;
        ((CardLayout)root.getLayout()).show(root, page);
        if (page.equals("acquired")) updateDirection();
    }

    private void rebuild(String current, String enteredHeading) {
        root.removeAll();
        root.add(homePage(), "home");
        root.add(acquiredPage(enteredHeading), "acquired");
        root.add(resultPage(), "result");
        go(current);
        root.revalidate();
        root.repaint();
    }

    private JPanel homePage() {
        Cover page = new Cover();
        page.setBackground(COVER);
        page.setLayout(new BorderLayout());
        page.setBorder(new EmptyBorder(25, 46, 25, 26));

        JPanel language = top(null);
        page.add(language, BorderLayout.SOUTH);
        page.add(Box.createVerticalStrut(language.getPreferredSize().height), BorderLayout.NORTH);

        JPanel actions = column();
        JButton first = plaque(t("先天起卦", "Congenital Casting"), this::castTime);
        JButton second = plaque(t("后天起卦", "Acquired Casting"), () -> go("acquired"));
        for (JButton button : new JButton[]{first, second}) {
            button.setAlignmentX(Component.CENTER_ALIGNMENT);
            button.setMaximumSize(new Dimension(390, 64));
            button.setPreferredSize(new Dimension(390,64));
        }

        JLabel firstText = label(t("未得卦先起数，以数起卦", "Obtain the numbers first, then form the hexagram"), 15);
        JLabel secondText = label(t("未得数先得卦，以卦起数", "Obtain the trigrams first, then derive the number"), 15);
        firstText.setAlignmentX(Component.CENTER_ALIGNMENT);
        secondText.setAlignmentX(Component.CENTER_ALIGNMENT);

        actions.add(first);
        actions.add(Box.createVerticalStrut(12));
        actions.add(firstText);
        actions.add(Box.createVerticalStrut(46));
        actions.add(second);
        actions.add(Box.createVerticalStrut(12));
        actions.add(secondText);

        JPanel center = new JPanel(new GridBagLayout());
        center.setOpaque(false);
        center.add(actions);
        page.actions = actions;
        page.add(center, BorderLayout.CENTER);
        return page;
    }

    private JPanel acquiredPage(String enteredHeading) {
        JPanel page = new JPanel(new BorderLayout(24,20));
        page.setBackground(PAPER);
        page.setBorder(new EmptyBorder(20,26,22,26));
        page.add(top("home"), BorderLayout.NORTH);

        compass.setEnglish(english);
        compass.setLowerLocked(remote);

        JPanel content = new JPanel(new GridLayout(1,2,24,0));
        content.setOpaque(false);
        JPanel dial = new JPanel(new BorderLayout(0,9));
        dial.setOpaque(false);
        JPanel mode = new JPanel(new GridLayout(1,2,8,0));
        mode.setOpaque(false);

        farButton = new ModeButton(t("远在天边", "Far Away"), remote);
        nearButton = new ModeButton(t("近在眼前", "Close at Hand"), !remote);
        ButtonGroup modes = new ButtonGroup();
        modes.add(farButton);
        modes.add(nearButton);

        farButton.addActionListener(e -> switchMode(true));
        nearButton.addActionListener(e -> switchMode(false));
        mode.add(farButton);
        mode.add(nearButton);
        dial.add(mode, BorderLayout.NORTH);
        dial.add(compass, BorderLayout.CENTER);

        JLabel help = label(t("以物为上卦，方位为下卦",
                "The object determines the upper trigram, the direction the lower"), 12);
        help.setHorizontalAlignment(SwingConstants.CENTER);
        dial.add(help, BorderLayout.SOUTH);
        content.add(dial);

        JPanel controls = column();
        controls.setBorder(new EmptyBorder(15,9,12,12));

        farInputs = column();
        originLabel = label("",16);
        targetLabel = label("",16);
        cityField(farInputs, t("算卦者在？", "Your city"), originLabel, () -> chooseCity(true));
        cityField(farInputs, t("求卦人在？", "Target city"), targetLabel, () -> chooseCity(false));

        JLabel headingLabel = label(t("面朝？", "Heading at casting"), 16);
        headingLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        farInputs.add(headingLabel);
        farInputs.add(Box.createVerticalStrut(8));

        heading = new JTextField(enteredHeading, 10);
        heading.setFont(FONT.deriveFont(19f));
        heading.setForeground(INK);
        heading.setBackground(LIGHT);
        heading.setSelectionColor(WOOD);
        heading.setSelectedTextColor(LIGHT);
        heading.setCaretColor(INK);
        heading.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),
                new EmptyBorder(7,9,7,9)));
        heading.getAccessibleContext().setAccessibleName(t("真北朝向，0 至 360 度", "True heading, 0 to 360 degrees"));
        JPanel headingRow = new JPanel(new BorderLayout(8,0));
        headingRow.setOpaque(false);
        headingRow.add(heading, BorderLayout.CENTER);
        headingRow.add(label("°",20), BorderLayout.EAST);
        headingRow.setMaximumSize(new Dimension(Integer.MAX_VALUE,45));
        headingRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        farInputs.add(headingRow);
        farInputs.add(Box.createVerticalStrut(6));
        farInputs.add(Box.createVerticalStrut(8));

        JPanel quick = new JPanel(new GridLayout(2,4,6,6));
        quick.setOpaque(false);
        String[] directions = english
                ? new String[]{"N","NE","E","SE","S","SW","W","NW"}
                : new String[]{"北","东北","东","东南","南","西南","西","西北"};

        for (int i = 0; i < 8; i++) {
            final int value = i*45;
            quick.add(button(directions[i], () -> heading.setText(String.valueOf(value))));
        }
        quick.setMaximumSize(new Dimension(Integer.MAX_VALUE,76));
        quick.setAlignmentX(Component.LEFT_ALIGNMENT);
        farInputs.add(quick);
        farInputs.setAlignmentX(Component.LEFT_ALIGNMENT);
        controls.add(farInputs);

        controls.add(Box.createVerticalStrut(24));
        selected = label("",19);
        selected.setAlignmentX(Component.LEFT_ALIGNMENT);
        controls.add(selected);
        controls.add(Box.createVerticalStrut(12));

        status = label("",14);
        status.setAlignmentX(Component.LEFT_ALIGNMENT);
        controls.add(status);
        controls.add(Box.createVerticalGlue());

        castButton = plaque(t("起卦", "Cast"), this::castAcquired);
        castButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        castButton.setMaximumSize(new Dimension(Integer.MAX_VALUE,57));
        castButton.setPreferredSize(new Dimension(320,57));
        controls.add(Box.createVerticalStrut(16));
        controls.add(castButton);
        content.add(controls);

        page.add(content, BorderLayout.CENTER);

        heading.getDocument().addDocumentListener(onChange(this::updateDirection));
        heading.addActionListener(e -> {
            if (castButton.isEnabled()) castAcquired();
        });
        updateDirection();
        return page;
    }

    private void cityField(JPanel panel, String title, JLabel value, Runnable action) {
        JLabel name = label(title,16);
        name.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(name);
        panel.add(Box.createVerticalStrut(6));

        JButton choose = button(t("选择", "Select"), action);
        JPanel field = new JPanel(new BorderLayout(7,0));
        field.setOpaque(false);
        field.setBorder(BorderFactory.createMatteBorder(0,0,1,0,LINE));
        value.setFont(FONT.deriveFont(15f));
        field.add(value,BorderLayout.CENTER);
        field.add(choose,BorderLayout.EAST);
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE,44));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(field);
        panel.add(Box.createVerticalStrut(18));
    }

    private void chooseCity(boolean own) {
        City result = new CityDialog(own).choose();
        if (result == null) return;

        if (own) {
            origin = result;
            settings.putInt("originCity", origin.getId());
        } else {
            target = result;
        }

        updateDirection();
    }

    private void switchMode(boolean far) {
        if (!remote) manualLower = compass.getLowerTrigram();
        remote = far;
        if (!remote) compass.setLowerTrigram(manualLower);
        updateDirection();
        root.revalidate();
        root.repaint();
    }

    static double parseHeading(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Heading required");
        double result;
        try {
            result = Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid heading");
        }
        if (!Double.isFinite(result) || result < 0 || result > 360) {
            throw new IllegalArgumentException("Invalid heading");
        }
        return result == 360 ? 0 : result;
    }

    static AcquiredTrigram direction(City from, City to, double heading) {
        double world = Projection.getAzimuth(from.getLatitude(), from.getLongitude(),
                to.getLatitude(), to.getLongitude());
        return AcquiredTrigram.fromAzimuth(Projection.getRelativeAzimuth(world,heading));
    }

    private void updateDirection() {
        if (heading == null || castButton == null || status == null) return;

        farInputs.setVisible(remote);
        originLabel.setText(cityName(origin));
        targetLabel.setText(cityName(target));
        originLabel.setToolTipText(cityName(origin));
        targetLabel.setToolTipText(cityName(target));

        compass.setLowerLocked(remote);
        boolean ready = true;
        String message = "";
        AcquiredTrigram lower = compass.getLowerTrigram();
        if (remote) {
            double trueHeading = Double.NaN;
            try {
                trueHeading = parseHeading(heading.getText());
            } catch (IllegalArgumentException ignored) {
            }
            compass.setHeading(trueHeading);

            if (origin == null || target == null) {
                ready = false;
                message = t("请选择双方所在城市", "Select both cities");
            } else if (!Double.isFinite(trueHeading)) {
                ready = false;
                message = t("请输入本次真北朝向（0–360°）", "Enter the true heading (0–360°)");
            } else {
                try {
                    double world = Projection.getAzimuth(origin.getLatitude(),origin.getLongitude(),
                            target.getLatitude(),target.getLongitude());
                    double relative = Projection.getRelativeAzimuth(world,trueHeading);
                    lower = AcquiredTrigram.fromAzimuth(relative);
                    compass.setLowerTrigram(lower);
                    message = String.format(Locale.ROOT,
                            t("<html>世界方位角：%.1f°<br>相对方位角：%.1f°</html>",
                                    "<html>World azimuth: %.1f°<br>Relative azimuth: %.1f°</html>"),
                            world,relative);
                } catch (IllegalArgumentException e) {
                    ready = false;
                    message = t("相同坐标或无效坐标，请改用近在眼前",
                            "Identical or invalid coordinates. Use Close at Hand.");
                }
            }
        } else {
            compass.setHeading(Double.NaN);
        }

        compass.setLowerKnown(!remote || ready);
        selected.setText(t("上卦：","Upper: ")+trigram(compass.getUpperTrigram())
                +"     "+t("下卦：","Lower: ")+(ready ? trigram(lower.toCongenital()) : "—"));
        status.setText(message);
        castButton.setEnabled(ready);
    }

    private String cityName(City city) {
        return city == null ? t("未选择", "Not selected") : city.getDisplayName(english);
    }

    private void castTime() {
        LocalDateTime time = LocalDateTime.now();
        lastResult = Casting.congenitalCasting(time.getYear(),time.getMonthValue(),
                time.getDayOfMonth(),time.getHour());
        lastTime = time;
        resultOrigin = "home";
        rebuildResult();
    }

    private void castAcquired() {
        updateDirection();
        if (!castButton.isEnabled()) return;

        LocalDateTime time = LocalDateTime.now();
        CongenitalTrigram upper = compass.getUpperTrigram();
        AcquiredTrigram lower;
        lastRemote = remote;

        if (remote) {
            double trueHeading = parseHeading(heading.getText());
            lastOrigin = origin;
            lastTarget = target;
            lastHeading = trueHeading;
            lastWorld = Projection.getAzimuth(origin.getLatitude(),origin.getLongitude(),
                    target.getLatitude(),target.getLongitude());
            lastRelative = Projection.getRelativeAzimuth(lastWorld,trueHeading);
            lower = AcquiredTrigram.fromAzimuth(lastRelative);
        } else {
            lower = compass.getLowerTrigram();
        }

        lastDirection = lower;
        lastResult = Casting.acquiredCasting(upper,lower.toCongenital(),time.getHour());
        lastTime = time;
        resultOrigin = "acquired";
        heading.setText("");
        rebuildResult();
    }

    private void rebuildResult() {
        rebuild("result", heading.getText());
    }

    private JPanel resultPage() {
        JPanel page = new JPanel(new BorderLayout(0,16));
        page.setBackground(PAPER);
        page.setBorder(new EmptyBorder(20,26,22,26));
        page.add(top(resultOrigin),BorderLayout.NORTH);
        if (lastResult == null) return page;

        JPanel body = new JPanel(new BorderLayout(0,18));
        body.setOpaque(false);
        body.setBorder(new EmptyBorder(0,6,0,6));
        JPanel diagrams = resultDiagrams(lastResult, texts, english);
        body.add(diagrams, BorderLayout.NORTH);

        StringBuilder details = new StringBuilder(lastTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        if (resultOrigin.equals("acquired")) {
            details.append("\n").append(lastRemote ? t("远在天边","Far Away") : t("近在眼前","Close at Hand"));
            if (lastRemote) {
                details.append("\n").append(cityName(lastOrigin)).append(" → ").append(cityName(lastTarget));
                details.append(String.format(Locale.ROOT,
                        t("\n世界方位角：%.1f°    起卦时真北朝向：%.1f°    相对方位角：%.1f°",
                                "\nWorld azimuth: %.1f°    True heading: %.1f°    Relative azimuth: %.1f°"),
                        lastWorld,lastHeading,lastRelative));
            }
            details.append("\n").append(t("上卦：","Upper trigram: ")).append(trigram(lastResult.getOriginal().getUpper()))
                    .append("    ").append(t("下卦：","Lower trigram: ")).append(trigram(lastDirection.toCongenital()));
        }

        String relation = lastResult.getRelation();
        details.append("\n").append(t("动爻：","Moving line: ")).append(lastResult.getMovingLine())
                .append("    ").append(t("本卦体用：","Original Ti / Yong: ")).append(relationText(relation))
                .append("    ").append(t("体用初断：","Initial reading: ")).append(relationHint(relation));

        JTextPane reading = readingPane(details.toString(),
                t("卦辞","Judgment"), texts.getJudgment(lastResult.getOriginal(),false),
                english ? texts.getJudgment(lastResult.getOriginal(),true) : "",
                t("爻辞","Line Statement"), texts.getLine(lastResult.getOriginal(),lastResult.getMovingLine(),false),
                english ? texts.getLine(lastResult.getOriginal(),lastResult.getMovingLine(),true) : "",
                english ? "English translation: James Legge, The Yî King (1882)." : "");

        JScrollPane scroll = new JScrollPane(reading);
        styleScroll(scroll);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        body.add(scroll, BorderLayout.CENTER);
        page.add(body, BorderLayout.CENTER);
        return page;
    }

    static JPanel resultDiagrams(Divination result, HexTextLookup texts, boolean english) {
        JPanel diagrams = new JPanel(new GridLayout(1,3,20,0));
        diagrams.setOpaque(false);
        diagrams.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1,0,1,0,LINE), new EmptyBorder(12,0,12,0)));

        diagrams.add(hexCard(result.getOriginal(), english ? "Original" : "本卦",
                result.getMovingLine(), texts, english));
        diagrams.add(hexCard(result.getMutual(), english ? "Mutual" : "互卦", 0, texts, english));
        diagrams.add(hexCard(result.getChanged(), english ? "Changed" : "变卦", 0, texts, english));
        return diagrams;
    }

    static JTextPane readingPane(String details, String judgmentTitle, String judgment,
                                String judgmentTranslation, String lineTitle, String line,
                                String lineTranslation, String credit) {
        JTextPane pane = new JTextPane();
        pane.setFont(FONT);
        pane.setEditable(false);
        pane.setOpaque(false);
        pane.setBorder(new EmptyBorder(0,0,12,12));
        pane.setForeground(INK);
        pane.setCaretColor(INK);
        pane.setSelectionColor(WOOD);
        pane.setSelectedTextColor(LIGHT);

        appendText(pane, details+"\n\n", 14);
        appendText(pane, judgmentTitle+"\n", 20);
        appendText(pane, judgment+"\n", 18);
        if (!judgmentTranslation.isEmpty()) appendText(pane, "\n"+judgmentTranslation+"\n", 15);
        appendText(pane, "\n"+lineTitle+"\n", 20);
        appendText(pane, line+"\n", 18);
        if (!lineTranslation.isEmpty()) appendText(pane, "\n"+lineTranslation+"\n", 15);
        if (!credit.isEmpty()) appendText(pane, "\n"+credit, 12);
        pane.setCaretPosition(0);
        return pane;
    }

    private static void appendText(JTextPane pane, String value, int size) {
        SimpleAttributeSet style = new SimpleAttributeSet();
        StyleConstants.setFontFamily(style, FONT.getFamily());
        StyleConstants.setFontSize(style, size);
        StyleConstants.setForeground(style, INK);
        StyledDocument document = pane.getStyledDocument();
        try {
            document.insertString(document.getLength(), value, style);
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
    }

    private String relationText(String relation) {
        if (!english) return relation;
        return switch (relation) {
            case "体用比和" -> "Ti and Yong in harmony";
            case "体生用" -> "Ti generates Yong";
            case "用生体" -> "Yong generates Ti";
            case "体克用" -> "Ti overcomes Yong";
            case "用克体" -> "Yong overcomes Ti";
            default -> relation;
        };
    }

    private String relationHint(String relation) {
        boolean favorable = relation.equals("体用比和") || relation.equals("用生体") || relation.equals("体克用");
        return favorable ? t("偏吉","Favorable") : t("偏凶","Unfavorable");
    }

    private static JPanel hexCard(Hex hex, String title, int moving, HexTextLookup texts, boolean english) {
        JPanel panel = new JPanel(new BorderLayout(0,7));
        panel.setOpaque(false);

        JLabel heading = centeredLabel(title,15);
        panel.add(heading,BorderLayout.NORTH);

        JPanel figure = new JPanel() {
            @Override
            protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                Graphics2D g = (Graphics2D)graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                int width = 70;
                int x = (getWidth()-width)/2;
                int y = (getHeight()-70)/2;
                for (int i = 6;i>=1;i--) {
                    g.setColor(i==moving ? MOVING : INK);
                    if (hex.getLine(i)==YinYang.YANG) {
                        g.fillRect(x,y,width,5);
                    } else {
                        g.fillRect(x,y,31,5);
                        g.fillRect(x+39,y,31,5);
                    }
                    y+=13;
                }
                g.dispose();
            }
        };
        figure.setOpaque(false);
        figure.setPreferredSize(new Dimension(100,78));
        figure.setName("hexFigure");
        panel.add(figure,BorderLayout.CENTER);

        JPanel names = new JPanel(new GridLayout(english ? 3 : 1,1,0,0));
        names.setOpaque(false);
        names.add(centeredLabel(texts.getName(hex,false),17));
        if (english) {
            for (String line : texts.getName(hex,true).split("\n")) {
                names.add(centeredLabel(line,13));
            }
        }
        panel.add(names,BorderLayout.SOUTH);
        return panel;
    }

    private static JLabel centeredLabel(String value, int size) {
        JLabel label = new JLabel(value,SwingConstants.CENTER);
        label.setForeground(INK);
        label.setFont(FONT.deriveFont((float)size));
        return label;
    }

    private static DocumentListener onChange(Runnable action) {
        return new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { action.run(); }
            public void removeUpdate(DocumentEvent e) { action.run(); }
            public void changedUpdate(DocumentEvent e) { action.run(); }
        };
    }

    private class CityDialog extends JDialog {
        private final JTextField query = new JTextField();
        private final DefaultListModel<City> model = new DefaultListModel<>();
        private final JList<City> matches = new JList<>(model);
        private final JLabel message = label("",13);
        private final JButton confirm = button(t("确定","Select"),this::accept);
        private final Timer debounce = new Timer(180,e -> search());
        private SwingWorker<List<City>,Void> worker;
        private City choice;

        CityDialog(boolean own) {
            super(Desktop.this,t(own ? "自身位置" : "目标位置",own ? "Your city" : "Target city"),true);
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);
            setSize(490,440);
            setLocationRelativeTo(Desktop.this);

            JPanel content = new JPanel(new BorderLayout(0,12));
            content.setBackground(PAPER);
            content.setBorder(new EmptyBorder(18,20,18,20));
            query.setFont(FONT.deriveFont(17f));
            query.setBackground(LIGHT);
            query.setForeground(INK);
            query.setSelectionColor(WOOD);
            query.setSelectedTextColor(LIGHT);
            query.setCaretColor(INK);
            query.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),
                    new EmptyBorder(7,9,7,9)));
            query.getAccessibleContext().setAccessibleName(t("搜索城市","Search city"));
            content.add(query,BorderLayout.NORTH);

            matches.setFont(FONT);
            matches.setForeground(INK);
            matches.setBackground(LIGHT);
            matches.setSelectionForeground(LIGHT);
            matches.setSelectionBackground(WOOD);
            matches.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            matches.setFixedCellHeight(36);
            matches.setCellRenderer(new DefaultListCellRenderer() {
                @Override
                public Component getListCellRendererComponent(JList<?> list,Object value,int index,boolean isSelected,boolean cellHasFocus) {
                    return super.getListCellRendererComponent(list,
                            value instanceof City city ? city.getDisplayName(english) : value,
                            index,isSelected,cellHasFocus);
                }
            });
            JScrollPane scroll = new JScrollPane(matches);
            styleScroll(scroll);
            scroll.setBorder(BorderFactory.createLineBorder(LINE));
            content.add(scroll,BorderLayout.CENTER);

            JPanel bottom = new JPanel(new BorderLayout());
            bottom.setOpaque(false);
            bottom.add(message,BorderLayout.CENTER);
            bottom.add(row(button(t("取消","Cancel"),this::dispose),confirm),BorderLayout.EAST);
            content.add(bottom,BorderLayout.SOUTH);

            setContentPane(content);
            confirm.setEnabled(false);
            debounce.setRepeats(false);
            message.setText(t("输入城市名（中文或英文）","Enter a city in Chinese or English"));
            query.getDocument().addDocumentListener(onChange(() -> {
                if (worker != null) worker.cancel(true);
                model.clear();
                confirm.setEnabled(false);
                debounce.restart();
            }));
            query.addActionListener(e -> {
                if (matches.getSelectedValue()!=null) accept();
                else { debounce.stop();search(); }
            });
            matches.addListSelectionListener(e -> confirm.setEnabled(matches.getSelectedValue()!=null));
            matches.addMouseListener(new MouseAdapter(){
                @Override public void mouseClicked(MouseEvent e) {
                    int i = matches.locationToIndex(e.getPoint());
                    if (e.getClickCount()==2 && i>=0 && matches.getCellBounds(i,i).contains(e.getPoint())) accept();
                }
            });
            matches.getInputMap().put(KeyStroke.getKeyStroke("ENTER"),"accept");
            matches.getActionMap().put("accept",new AbstractAction(){
                @Override public void actionPerformed(ActionEvent e) {CityDialog.this.accept();}
            });
            query.getInputMap().put(KeyStroke.getKeyStroke("DOWN"),"results");
            query.getActionMap().put("results",new AbstractAction(){
                @Override public void actionPerformed(ActionEvent e) {
                    if (!model.isEmpty()) {matches.setSelectedIndex(0);matches.requestFocusInWindow();}
                }
            });
            getRootPane().registerKeyboardAction(e -> dispose(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        }

        private void search() {
            String input = query.getText().trim();
            if (worker!=null) worker.cancel(true);
            model.clear();
            if (input.isEmpty()) {
                message.setText(t("输入城市名","Enter a city"));
                return;
            }
            message.setText(t("搜索中…","Searching…"));

            worker = new SwingWorker<>() {
                @Override protected List<City> doInBackground() throws Exception {
                    return cities.search(input,25);
                }
                @Override protected void done() {
                    if (isCancelled() || worker != this || !isDisplayable()) return;
                    try {
                        List<City> results = get();
                        for (City city : results) model.addElement(city);
                        message.setText(results.isEmpty() ? t("未找到城市","No cities found") : "");
                        if (!results.isEmpty()) matches.setSelectedIndex(0);
                    } catch (CancellationException ignored) {
                    } catch (Exception e) {
                        message.setText(t("城市查询失败","City search failed"));
                    }
                }
            };
            worker.execute();
        }

        private void accept() {
            choice = matches.getSelectedValue();
            if (choice!=null) dispose();
        }

        City choose() {
            setVisible(true);
            return choice;
        }

        @Override
        public void dispose() {
            debounce.stop();
            if(worker!=null) worker.cancel(true);
            super.dispose();
        }
    }

    private static void styleScroll(JScrollPane scroll) {
        for (JScrollBar bar : new JScrollBar[]{scroll.getVerticalScrollBar(),scroll.getHorizontalScrollBar()}) {
            bar.setUI(new BasicScrollBarUI() {
                @Override
                protected void configureScrollBarColors() {
                    thumbColor = LINE;
                    thumbHighlightColor = LINE;
                    thumbLightShadowColor = LINE;
                    thumbDarkShadowColor = LINE;
                    trackColor = PAPER;
                    trackHighlightColor = COVER;
                }

                @Override
                protected JButton createDecreaseButton(int orientation) {
                    return scrollArrow();
                }

                @Override
                protected JButton createIncreaseButton(int orientation) {
                    return scrollArrow();
                }

                private JButton scrollArrow() {
                    JButton button = new JButton();
                    button.setPreferredSize(new Dimension(0,0));
                    button.setMinimumSize(new Dimension(0,0));
                    button.setMaximumSize(new Dimension(0,0));
                    button.setFocusable(false);
                    return button;
                }
            });
            bar.setBackground(PAPER);
            bar.setPreferredSize(new Dimension(10,10));
        }
    }

    static class ModeButton extends JToggleButton {
        ModeButton(String title, boolean selected) {
            super(title,selected);
            setUI(new BasicToggleButtonUI());
            setFont(FONT);
            setBorder(new EmptyBorder(10,5,10,5));
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setForeground(isSelected() ? LIGHT : INK);
            addItemListener(e -> {
                setForeground(isSelected() ? LIGHT : INK);
                repaint();
            });
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D)graphics.create();
            boolean selected = isSelected();
            g.setColor(selected ? WOOD : getModel().isPressed() ? COVER
                    : getModel().isRollover() ? LIGHT : PAPER);
            g.fillRect(0,0,getWidth(),getHeight());
            g.setColor(selected ? GOLD : LINE);
            g.drawRect(0,0,getWidth()-1,getHeight()-1);
            if (hasFocus()) {
                g.setColor(selected ? LIGHT : WOOD);
                g.drawRect(3,3,getWidth()-7,getHeight()-7);
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    static class PaperButton extends JButton {
        PaperButton(String title) {
            super(title);
            setUI(new BasicButtonUI());
            setFont(FONT);
            setForeground(INK);
            setBorder(new EmptyBorder(7,13,7,13));
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setRolloverEnabled(true);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D)graphics.create();
            g.setColor(getModel().isPressed() ? COVER : getModel().isRollover() ? LIGHT : PAPER);
            g.fillRect(0,0,getWidth(),getHeight());
            g.setColor(LINE);
            g.drawRect(0,0,getWidth()-1,getHeight()-1);
            if (hasFocus()) {
                g.setColor(WOOD);
                g.drawRect(3,3,getWidth()-7,getHeight()-7);
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    private static class Plaque extends JButton {
        Plaque(String title) {
            super(title);
            setUI(new BasicButtonUI());
            setOpaque(false);
            setFont(FONT.deriveFont(21f));
            setForeground(LIGHT);
            setBorder(new EmptyBorder(13,22,13,22));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setRolloverEnabled(true);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D)graphics.create();
            g.setColor(!isEnabled() ? LINE : getModel().isPressed() ? INK
                    : getModel().isRollover() ? Color.decode("#66372B") : WOOD);
            g.fillRect(0,0,getWidth(),getHeight());
            g.setColor(GOLD);
            g.drawRect(4,4,getWidth()-9,getHeight()-9);
            g.drawRect(7,7,getWidth()-15,getHeight()-15);
            g.drawPolyline(new int[]{13,13,28},new int[]{29,13,13},3);
            g.drawPolyline(new int[]{18,18,24},new int[]{24,18,18},3);
            if (hasFocus()) {
                g.setColor(LIGHT);
                g.drawRect(2,2,getWidth()-5,getHeight()-5);
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    static class Cover extends JPanel {
        private final Random random = new Random();
        private final List<Font> fonts = new ArrayList<>();
        private final String[] glyphs = {"乾","兑","离","震","巽","坎","艮","坤"};
        private final float[] x = new float[8];
        private final float[] y = new float[8];
        private final long[] start = new long[8];
        private final long[] duration = new long[8];
        private final Font[] style = new Font[8];
        private final Timer animation = new Timer(40,e -> repaint());
        private JPanel actions;

        Cover() {
            for (String file : new String[]{"serif.otf","brush.ttf","grass.ttf","seal.ttf"}) {
                try (InputStream stream = getClass().getResourceAsStream("/fonts/"+file)) {
                    if (stream != null) fonts.add(Font.createFont(Font.TRUETYPE_FONT,stream));
                } catch (Exception ignored) {
                }
            }
            if (fonts.isEmpty()) fonts.add(FONT);
            addHierarchyListener(e -> {
                if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED)!=0) {
                    if (isShowing()) animation.start(); else animation.stop();
                }
            });
        }

        @Override
        public void removeNotify() {
            animation.stop();
            super.removeNotify();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D)graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            int cornerSize = Math.min(170, Math.min(getWidth()*23/100, getHeight()*28/100));
            int spine = Math.min(36,getWidth()*9/100);
            long now = System.currentTimeMillis();
            Rectangle occupied = actions == null || actions.getParent() == null ? new Rectangle()
                    : SwingUtilities.convertRectangle(actions.getParent(),actions.getBounds(),this);
            occupied.grow(25,25);
            Rectangle corner = new Rectangle(getWidth()-cornerSize-10,0,cornerSize+10,cornerSize+10);
            Rectangle language = new Rectangle(getWidth()-110,getHeight()-75,110,75);

            for (int i=0;i<glyphs.length;i++) {
                int old = (int)duration[i];
                if (now-start[i]>=duration[i] || style[i]==null) {
                    x[i]=0.13f+random.nextFloat()*0.78f;
                    y[i]=0.16f+random.nextFloat()*0.72f;
                    Font font = fonts.get(random.nextInt(fonts.size()));
                    if (!font.canDisplay(glyphs[i].charAt(0))) font=FONT;
                    style[i]=font.deriveFont(36f+random.nextFloat()*34);
                    duration[i]=6500+random.nextInt(6500);
                    start[i]=now-(old==0 ? random.nextInt((int)duration[i]) : 0);
                }
                g.setFont(style[i]);
                int px=(int)(x[i]*getWidth());
                int py=(int)(y[i]*getHeight());
                Rectangle bounds=new Rectangle(px,py-g.getFontMetrics().getAscent(),
                        g.getFontMetrics().stringWidth(glyphs[i]),g.getFontMetrics().getHeight());
                if (occupied.intersects(bounds) || corner.intersects(bounds) || language.intersects(bounds)
                        || bounds.x < spine+8 || bounds.x+bounds.width > getWidth()-8) continue;
                double progress=(now-start[i])/(double)duration[i];
                int alpha=(int)(48*Math.pow(Math.sin(Math.PI*progress),2));
                g.setColor(new Color(81,42,35,alpha));
                g.drawString(glyphs[i],px,py);
            }
            drawBinding(g,spine);
            drawCorner(g,cornerSize);
            g.dispose();
        }

        private void drawBinding(Graphics2D g, int spine) {
            g.setColor(Color.decode("#AE9476"));
            g.fillRect(0,0,spine,getHeight());
            g.setColor(Color.decode("#91785B"));
            g.setStroke(new BasicStroke(1f));
            g.drawLine(spine,0,spine,getHeight());

            double holeX = spine*0.64;
            Color thread = Color.decode("#625F4E");
            g.setColor(thread);
            g.setStroke(new BasicStroke(2.25f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(holeX,0,holeX,getHeight()));

            for (int i=0;i<4;i++) {
                double y = getHeight()*(0.14+0.24*i);
                g.setColor(Color.decode("#5B4631"));
                g.fill(new Ellipse2D.Double(holeX-4,y-4,8,8));
                g.setColor(thread);
                g.draw(new Line2D.Double(0,y-1.7,holeX,y));
                g.draw(new Line2D.Double(0,y+1.7,holeX,y));
                g.setColor(Color.decode("#7E7A60"));
                g.fill(new Ellipse2D.Double(holeX-1.8,y-1.8,3.6,3.6));
            }
        }

        private void drawCorner(Graphics2D g, int size) {
            Graphics2D window = (Graphics2D)g.create();
            window.translate(getWidth(),0);
            window.scale(-size/100.0,size/100.0);
            window.setStroke(new BasicStroke(3f,BasicStroke.CAP_BUTT,BasicStroke.JOIN_MITER));
            window.setColor(WOOD);

            Path2D path = new Path2D.Double();
            path.moveTo(100,0);
            path.lineTo(100,11);
            path.lineTo(11,11);
            path.lineTo(11,100);
            path.lineTo(0,100);
            path.moveTo(11,38);
            path.lineTo(38,38);
            path.lineTo(38,11);
            path.moveTo(38,38);
            path.lineTo(62,38);
            path.lineTo(62,24);
            path.lineTo(76,24);
            path.lineTo(76,11);
            path.moveTo(38,38);
            path.lineTo(38,62);
            path.lineTo(24,62);
            path.lineTo(24,76);
            path.lineTo(11,76);
            window.draw(path);

            window.setStroke(new BasicStroke(1f));
            window.draw(new Line2D.Double(5,5,100,5));
            window.draw(new Line2D.Double(5,5,5,100));
            window.dispose();
        }
    }
}
