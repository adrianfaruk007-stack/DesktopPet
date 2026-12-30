import javax.sound.sampled.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import javax.imageio.ImageIO;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Desktop pet for the original white-haired, pink-gilled character.
 *
 * Put character.png in the same folder as Pet.java.
 * Run:
 *   javac Pet.java
 *   java Pet
 */
public class Pet extends JPanel {
    private static final int PET_HEIGHT = 250;
    private static final int TICK_MS = 30;
    private static final double SPEED = 1.35;

    private final JWindow window = new JWindow();
    private final BufferedImage character;

    private BufferedImage walk1;
    private BufferedImage walk2;
    private BufferedImage sit;
    private boolean sitting = false;
    private BufferedImage laugh;
    private int laughing = 0;   // ticks left to laugh
    private BufferedImage cry;
    private int crying = 0;     // ticks left to cry
    private BufferedImage tired;
    private int sleepy = 0;     // ticks left to yawn

    // Dancing (optional, off until chosen in the menu)
    private volatile Thread listener;          // null = dancing is off
    private volatile long lastSound;
    private static final int COUNT = 15;       // ticks per dance count (0.45 s)
    private int danceTicks = 0;
    private BufferedImage floss1, floss2;      // optional floss pictures

    // Tricks he does on his own while walking, every 20 to 40 seconds
    private static final int MOONWALK = 0, AIRWALK = 1, KNOCK = 2, TRICK_TIME = 150;
    private int trick = 0;
    private int trickTicks = 0;        // time left in the current trick
    private int nextTrick = 700;       // time until the next one
    private BufferedImage knock1, knock2;   // optional: fist back, fist on the glass
    private BufferedImage[] moon;      // optional moonwalk pictures
    private int chosenMove = 0;        // dance move picked in the menu
    // Activities with their own two pictures
    private static final int LISTEN = 0, READ_WALK = 1, READ_SIT = 2, CALL = 3;
    private static final String[] FILES = {"listen", "readwalk", "read", "call"};
    private static final String[] NAMES = {"Headphones", "Read while walking", "Sit and read", "Phone call"};
    private static final int[] LASTS = {300, 400, 500, 300};      // ticks
    private final BufferedImage[][] acts = new BufferedImage[4][];
    private int activity = 0;
    private int activityTicks = 0;     // time left, 0 = no activity
    private boolean arriving = false;  // walking back in from the other side
    private int chosenTicks = 0;       // time left to perform it
    private boolean grooving;                  // dancing right now

    private int x;
    private int y;
    private int direction = 1;
    private double step = 0;   // carries the fraction of SPEED between ticks
    private int tick = 0;
    private int jump = -1;   // -1 means not jumping
    private boolean dragging = false;
    private boolean following = false;
    private boolean atMouse = false;
    private int followTicks = 0;
    private int clicks = 0;
    private double fallSpeed = 0;
    private BufferedImage down;
    private BufferedImage up;
    private BufferedImage angry;
    private BufferedImage crash;
    private BufferedImage brush1, brush2;   // optional: brushing off the dust
    private int downTicks = 0;   // time left on the floor after a fall
    private boolean thinking = false;
    private int happyJumps = 0;
    // His memory: the recent messages of this chat
    private static final List<String> history = new ArrayList<>();
    private static final String MODEL = "docfizz:latest";
    private final JWindow bubble = new JWindow();
    private final JTextArea bubbleText = new JTextArea();
    private Timer bubbleTimer;

    private final JPanel bubblePanel = new CloudPanel();

    // Draws the cloud bubble and the test tubes behind the words
    static class CloudPanel extends JPanel {
        CloudPanel() {
            super(new BorderLayout());
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();

            // Big cloud: a box with round puffs all around its edge
            int left = 28, top = 24, bw = w - 56, bh = h - 80;
            Area cloud = new Area(new Rectangle(left, top, bw, bh));
            int across = Math.max(1, bw / 30);
            for (int i = 0; i <= across; i++) {
                double px = left + bw * i / (double) across;
                puff(cloud, px, top, 21);
                puff(cloud, px, top + bh, 21);
            }
            int down = Math.max(1, bh / 30);
            for (int i = 0; i <= down; i++) {
                double py = top + bh * i / (double) down;
                puff(cloud, left, py, 21);
                puff(cloud, left + bw, py, 21);
            }
            // Little clouds leading down to his head
            cloud.add(new Area(new Ellipse2D.Double(w / 2.0 - 4, h - 30, 24, 17)));
            cloud.add(new Area(new Ellipse2D.Double(w / 2.0 - 12, h - 11, 13, 9)));

            g.setColor(new Color(205, 245, 225));   // mint green
            g.fill(cloud);
            g.setColor(new Color(75, 60, 110));     // purple outline
            g.setStroke(new BasicStroke(2.2f));
            g.draw(cloud);

            testTube(g, 24, h - 58, -0.55, new Color(255, 130, 180));
            testTube(g, w - 22, 32, 0.55, new Color(150, 110, 240));
            g.dispose();
        }

        private void puff(Area cloud, double x, double y, double r) {
            cloud.add(new Area(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2)));
        }

        private void testTube(Graphics2D graphics, int x, int y, double angle, Color liquid) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.translate(x, y);
            g.rotate(angle);
            Area glass = new Area(new RoundRectangle2D.Double(-7, -22, 14, 44, 14, 14));
            glass.add(new Area(new Rectangle(-7, -22, 14, 10)));   // flat top
            g.setColor(new Color(240, 250, 255));
            g.fill(glass);
            Area juice = new Area(glass);
            juice.intersect(new Area(new Rectangle(-7, -2, 14, 26)));
            g.setColor(liquid);
            g.fill(juice);
            g.setColor(Color.WHITE);
            g.fillOval(-3, 5, 4, 4);
            g.fillOval(1, 13, 3, 3);
            g.setColor(new Color(75, 60, 110));
            g.setStroke(new BasicStroke(2f));
            g.draw(glass);
            g.drawLine(-10, -22, 10, -22);   // rim
            g.dispose();
        }
    }
    private Timer clickTimer;
    private boolean paused = false;
    private Point dragOffset;
    private Rectangle usableScreen;

    private Pet(BufferedImage image) {
        this.character = image;

        try {
            walk1 = ImageIO.read(new File("walk1.png"));
            walk2 = ImageIO.read(new File("walk2.png"));
            sit = ImageIO.read(new File("sit.png"));
            laugh = ImageIO.read(new File("laugh.png"));
            cry = ImageIO.read(new File("cry.png"));
            tired = ImageIO.read(new File("tired.png"));
            down = ImageIO.read(new File("down.png"));
            up = ImageIO.read(new File("up.png"));
            angry = ImageIO.read(new File("angry.png"));
            crash = ImageIO.read(new File("crash.png"));
            brush1 = optional("brush1");
            brush2 = optional("brush2");
            if (brush2 == null) brush1 = null;   // needs both
            if (new File("floss1.png").exists() && new File("floss2.png").exists()) {
                floss1 = ImageIO.read(new File("floss1.png"));
                floss2 = ImageIO.read(new File("floss2.png"));
            }
            for (int a = 0; a < FILES.length; a++) {
                BufferedImage first = optional(FILES[a] + "1");
                BufferedImage second = optional(FILES[a] + "2");
                if (first != null && second != null) acts[a] = new BufferedImage[]{first, second};
            }
            BufferedImage[] frames = new BufferedImage[4];
            boolean all = true;
            for (int i = 0; i < 4; i++) {
                File file = new File("moon" + (i + 1) + ".png");
                if (!file.exists()) file = new File("moon" + (i + 1) + " (1).png");   // browser rename
                if (file.exists()) frames[i] = ImageIO.read(file);
                if (frames[i] == null) {
                    all = false;
                    System.out.println("Missing moonwalk frame " + (i + 1) + " in " + new File("").getAbsolutePath());
                }
            }
            if (all) moon = frames;
            knock1 = optional("knock1");
            knock2 = optional("knock2");
            if (knock2 == null) knock1 = null;   // needs both
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(null, "Could not load walk1.png, walk2.png, sit.png, laugh.png, cry.png, tired.png, down.png, up.png, angry.png or crash.png");
            System.exit(1);
        }

        // Make the window wide enough for the widest picture
        double widest = 0;
        for (BufferedImage pic : new BufferedImage[]{image, walk1, walk2, laugh, cry, tired, angry}) {
            widest = Math.max(widest, pic.getWidth() / (double) pic.getHeight());
        }
        widest = Math.max(widest, 0.68 * sit.getWidth() / sit.getHeight());
        widest = Math.max(widest, 0.68 * up.getWidth() / up.getHeight());
        if (brush1 != null) {
            widest = Math.max(widest, brush1.getWidth() / (double) brush1.getHeight());
        }
        if (floss1 != null) {
            widest = Math.max(widest, floss1.getWidth() / (double) floss1.getHeight());
            widest = Math.max(widest, floss2.getWidth() / (double) floss2.getHeight());
        }
        if (knock1 != null) {
            widest = Math.max(widest, knock1.getWidth() / (double) knock1.getHeight());
            widest = Math.max(widest, knock2.getWidth() / (double) knock2.getHeight());
        }
        if (moon != null) {
            for (BufferedImage pic : moon) {
                widest = Math.max(widest, pic.getWidth() / (double) pic.getHeight());
            }
        }
        for (int a = 0; a < acts.length; a++) {
            if (acts[a] == null) continue;
            for (BufferedImage pic : acts[a]) {
                double scale = a == READ_SIT ? 0.7 : 1;
                widest = Math.max(widest, scale * pic.getWidth() / pic.getHeight());
            }
        }
        int petWidth = (int) Math.ceil(PET_HEIGHT * widest) + 20;

        petWidth = Math.max(petWidth, PET_HEIGHT + 20);   // room to lie flat

        setOpaque(false);
        setPreferredSize(new Dimension(petWidth, PET_HEIGHT));

        window.setBackground(new Color(0, 0, 0, 0));
        window.setAlwaysOnTop(true);
        window.setType(Window.Type.UTILITY);
        window.add(this);
        window.pack();

        usableScreen = GraphicsEnvironment
            .getLocalGraphicsEnvironment()
            .getMaximumWindowBounds();

        x = usableScreen.x + 40;
        y = usableScreen.y + usableScreen.height - PET_HEIGHT;
        window.setLocation(x, y);

        bubbleText.setEditable(false);
        bubbleText.setLineWrap(true);
        bubbleText.setWrapStyleWord(true);
        bubbleText.setFont(new Font("Ink Free", Font.BOLD, 17));   // messy handwriting
        bubbleText.setOpaque(false);
        bubbleText.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 7));
        bubbleText.setForeground(new Color(85, 70, 120));   // soft purple
        bubblePanel.setOpaque(false);
        bubblePanel.setBorder(BorderFactory.createEmptyBorder(34, 48, 66, 48));
        bubblePanel.add(bubbleText);
        bubble.setBackground(new Color(0, 0, 0, 0));
        bubble.add(bubblePanel);
        bubble.setAlwaysOnTop(true);

        installMouseControls();
        window.setVisible(true);

        Timer timer = new Timer(TICK_MS, e -> updatePet());
        timer.start();
    }

    // Reads name.png, or "name (1).png" if the browser renamed it
    private static BufferedImage optional(String name) throws IOException {
        File file = new File(name + ".png");
        if (!file.exists()) file = new File(name + " (1).png");
        if (file.exists()) return ImageIO.read(file);
        System.out.println("Not found: " + name + ".png");
        return null;
    }

    private void installMouseControls() {
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (SwingUtilities.isRightMouseButton(e)) {
                    showMenu(e);
                    return;
                }

                if (SwingUtilities.isLeftMouseButton(e)) {
                    dragging = true;
                    dragOffset = e.getPoint();
                }
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && downTicks == 0) {
                    clicks = e.getClickCount();
                    clickTimer.restart();   // wait for more taps
                }
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                boolean sitDown = e.getWheelRotation() > 0;
                stopActions();
                sitting = sitDown;
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (!dragging) return;
                jump = -1;

                Point screenPoint = e.getLocationOnScreen();
                x = screenPoint.x - dragOffset.x;
                y = screenPoint.y - dragOffset.y;
                window.setLocation(x, y);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    dragging = false;
                }
            }
        };

        clickTimer = new Timer(350, ev -> {
            boolean wasSitting = sitting;
            stopActions();
            if (clicks == 1 && !wasSitting) jump = 0;
            else if (clicks == 2) crying = 200;
            else if (clicks >= 3) laughing = 200;
        });
        clickTimer.setRepeats(false);

        addMouseWheelListener(mouse);
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    private void stopActions() {
        arriving = false;
        activityTicks = 0;
        laughing = 0;
        crying = 0;
        sleepy = 0;
        jump = -1;
        sitting = false;
        paused = false;
        following = false;
        atMouse = false;
        happyJumps = 0;
        trickTicks = 0;
        chosenTicks = 0;
    }

    private void startTrick(int which) {
        stopActions();
        if (!thinking) bubble.setVisible(false);   // a bubble would cancel it
        trick = which;
        trickTicks = TRICK_TIME;
    }

    // What he does after reappearing: usually a dance, sometimes a trick
    private void perform() {
        List<Integer> ready = new ArrayList<>();
        for (int i = 0; i < acts.length; i++) if (acts[i] != null) ready.add(i);
        int pick = (int) (Math.random() * (ready.size() + 3));
        if (pick < ready.size()) startActivity(ready.get(pick));
        else if (pick == ready.size()) startTrick(KNOCK);
        else if (pick == ready.size() + 1) startTrick(AIRWALK);
        else {
            startMove((int) (Math.random() * (floss1 != null ? 5 : 4)));
            chosenTicks = COUNT * 16;      // about 7 seconds
        }
    }

    private void startActivity(int which) {
        stopActions();
        if (!thinking) bubble.setVisible(false);
        activity = which;
        activityTicks = LASTS[which];
    }

    private void startMove(int which) {
        stopActions();
        if (!thinking) bubble.setVisible(false);
        chosenMove = which;
        chosenTicks = COUNT * 8;
        danceTicks = 0;
    }

    // ----- Dancing: listens to what the PC is playing -----
    private void startDancing() {
        AudioFormat format = new AudioFormat(44100, 16, 2, true, false);
        DataLine.Info wanted = new DataLine.Info(TargetDataLine.class, format);
        // Only "loopback" devices, so the microphone is never used
        for (Mixer.Info info : AudioSystem.getMixerInfo()) {
            if (!info.getName().toLowerCase()
                    .matches(".*(stereo mix|what u hear|cable output|monitor of).*")) continue;
            try {
                Mixer mixer = AudioSystem.getMixer(info);
                if (!mixer.isLineSupported(wanted)) continue;
                TargetDataLine line = (TargetDataLine) mixer.getLine(wanted);
                line.open(format);
                line.start();
                Thread thread = new Thread(() -> listen(line));
                thread.setDaemon(true);
                listener = thread;
                thread.start();
                say("Put some music on!", 2500);
                return;
            } catch (LineUnavailableException ex) {
                ex.printStackTrace();
            }
        }
        say("I can't hear your PC. Enable \"Stereo Mix\" in Windows sound settings.", 9000);
    }

    private void listen(TargetDataLine line) {
        byte[] data = new byte[4096];          // about 23 ms of sound
        while (listener == Thread.currentThread()) {
            int count = line.read(data, 0, data.length);
            double sum = 0;
            for (int i = 0; i + 1 < count; i += 2) {
                double v = (short) ((data[i] & 0xff) | (data[i + 1] << 8)) / 32768.0;
                sum += v * v;
            }
            double loud = Math.sqrt(sum / Math.max(1, count / 2));
            if (loud > 0.01) lastSound = System.currentTimeMillis();
        }
        line.close();
    }

    // ----- The brain: talks to Ollama on this laptop -----
    private void talk() {
        if (thinking) return;   // one question at a time
        String message = JOptionPane.showInputDialog(null, "Say something to him:");
        if (message == null || message.trim().isEmpty() || thinking) return;
        stopActions();
        thinking = true;
        say("Hmm...", 130000);

        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return askModel(message);
            }

            @Override
            protected void done() {
                thinking = false;
                try {
                    String reply = get();
                    say(removeTags(reply), 12000);
                    stopActions();
                    react(pickMood(message, reply));
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    String why = cause instanceof java.net.ConnectException
                            ? "Is Ollama running?" : String.valueOf(cause.getMessage());
                    say("My brain is offline. " + why, 8000);
                    ex.printStackTrace();
                }
            }
        }.execute();
    }

    private static String toMessage(String role, String text) {
        String safe = text.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", " ").replace("\t", " ");
        return "{\"role\":\"" + role + "\",\"content\":\"" + safe + "\"}";
    }

    // Choose how to act: first from your words, then from his tag
    static String pickMood(String question, String reply) {
        String q = question.toLowerCase();
        if (q.matches("(?s).*\\b(sad|died|lost|failed|cry|hurt|sorry)\\b.*")) return "sad";
        if (q.matches("(?s).*\\b(joke|funny|laugh|haha|lol)\\b.*")) return "laugh";
        if (q.matches("(?s).*\\b(tired|sleep|sleepy|bored)\\b.*")) return "tired";
        if (q.matches("(?s).*\\b(happy|great|won(?!['\\u2019])|passed|love|jump)\\b.*")) return "happy";
        if (q.matches("(?s).*\\b(sit|relax|rest)\\b.*")) return "sit";

        Matcher tag = Pattern.compile("\\[(happy|sad|laugh|tired|sit|calm)\\]")
                .matcher(reply.toLowerCase());
        return tag.find() ? tag.group(1) : "calm";
    }

    static String removeTags(String reply) {
        return reply.replaceAll("(?i)\\[(happy|sad|laugh|tired|sit|calm)\\]", "").trim();
    }

    private void react(String mood) {
        switch (mood) {
            case "happy": happyJumps = 3; break;
            case "sad":   crying = 200; break;
            case "laugh": laughing = 200; break;
            case "tired": sleepy = 200; break;
            case "sit":   sitting = true; break;
            default:      break;
        }
    }

    private String askModel(String message) throws Exception {
        List<String> messages = new ArrayList<>(history);
        messages.add(toMessage("user", message + "\n(Answer in one or two short sentences. Start with one mood tag: [happy] [sad] [laugh] [tired] [sit] or [calm].)"));
        String body = "{\"model\":\"" + MODEL + "\",\"messages\":["
                + String.join(",", messages)
                + "],\"think\":false,\"stream\":false}";

        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:11434/api/chat"))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(120))
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        String json = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString()).body();

        Matcher m = Pattern.compile("\"content\":\"((?:[^\"\\\\]++|\\\\.)*+)\"").matcher(json);
        if (!m.find()) throw new IOException("Unexpected reply: " + json);

        // Turn codes such as \n and \" back into normal characters
        Matcher e = Pattern.compile("\\\\(u[0-9a-fA-F]{4}|.)").matcher(m.group(1));
        StringBuffer out = new StringBuffer();
        while (e.find()) {
            String c = e.group(1);
            if (c.length() > 1) c = String.valueOf((char) Integer.parseInt(c.substring(1), 16));
            else if (c.equals("n")) c = "\n";
            else if (c.equals("t") || c.equals("r")) c = " ";
            e.appendReplacement(out, Matcher.quoteReplacement(c));
        }
        e.appendTail(out);
        String reply = out.toString().trim();

        history.add(toMessage("user", message));
        history.add(toMessage("assistant", removeTags(reply)));
        while (history.size() > 12) {   // keep the last 6 exchanges
            history.remove(0);
        }
        return reply;
    }

    private void say(String text, int milliseconds) {
        if (bubbleTimer != null) bubbleTimer.stop();
        bubbleText.setText(text);
        bubbleText.setSize(220, Short.MAX_VALUE);
        bubble.setSize(316, bubbleText.getPreferredSize().height + 100);
        bubble.validate();
        bubble.repaint();
        placeBubble();
        bubble.setVisible(true);
        bubbleTimer = new Timer(milliseconds, ev -> bubble.setVisible(false));
        bubbleTimer.setRepeats(false);
        bubbleTimer.start();
    }

    private void placeBubble() {
        int bx = window.getX() + window.getWidth() / 2 - bubble.getWidth() / 2;
        int by = window.getY() - bubble.getHeight();
        bx = Math.max(usableScreen.x,
                Math.min(bx, usableScreen.x + usableScreen.width - bubble.getWidth()));
        bubble.setLocation(bx, Math.max(usableScreen.y, by));
    }

    private int floorY() {
        return usableScreen.y + usableScreen.height - PET_HEIGHT;
    }

    private void showMenu(MouseEvent e) {
        JPopupMenu menu = new JPopupMenu();

        JMenuItem pauseItem = new JMenuItem(paused ? "Resume" : "Pause");
        pauseItem.addActionListener(ev -> paused = !paused);

        JMenuItem sitItem = new JMenuItem(sitting ? "Stand up" : "Sit");
        sitItem.addActionListener(ev -> {
            boolean sitDown = !sitting;
            stopActions();
            sitting = sitDown;
        });

        JMenuItem laughItem = new JMenuItem("Laugh");
        laughItem.addActionListener(ev -> {
            stopActions();
            laughing = 200;   // about 6 seconds
        });

        JMenuItem cryItem = new JMenuItem("Cry");
        cryItem.addActionListener(ev -> {
            stopActions();
            crying = 200;     // about 6 seconds
        });

        JMenuItem tiredItem = new JMenuItem("Tired");
        tiredItem.addActionListener(ev -> {
            stopActions();
            sleepy = 200;     // about 6 seconds
        });

        JMenuItem followItem = new JMenuItem(following ? "Stop following" : "Follow mouse");
        followItem.addActionListener(ev -> {
            boolean start = !following;
            stopActions();
            following = start;
            followTicks = 0;
        });

        JMenuItem talkItem = new JMenuItem("Talk...");
        talkItem.addActionListener(ev -> talk());

        JMenu tricks = new JMenu("Tricks");
        String[] trickNames = {"Moonwalk", "Air walk", "Knock"};   // same order as the constants
        for (int i = 0; i < trickNames.length; i++) {
            int which = i;
            JMenuItem item = new JMenuItem(trickNames[i]);
            item.addActionListener(ev -> startTrick(which));
            tricks.add(item);
        }

        JMenu moves = new JMenu("Dance moves");
        String[] moveNames = {"Step", "Hop", "Squat", "Spin", "Floss"};
        for (int i = 0; i < (floss1 != null ? 5 : 4); i++) {
            int which = i;
            JMenuItem item = new JMenuItem(moveNames[i]);
            item.addActionListener(ev -> startMove(which));
            moves.add(item);
        }

        JMenu activities = new JMenu("Activities");
        for (int i = 0; i < acts.length; i++) {
            int which = i;
            JMenuItem item = new JMenuItem(NAMES[i]);
            item.setEnabled(acts[i] != null);      // greyed out = pictures missing
            item.addActionListener(ev -> startActivity(which));
            activities.add(item);
        }

        JCheckBoxMenuItem danceItem =
                new JCheckBoxMenuItem("Dance to music", listener != null);
        danceItem.addActionListener(ev -> {
            if (listener == null) startDancing();
            else listener = null;
        });

        JMenuItem resetItem = new JMenuItem("Return to taskbar");
        resetItem.addActionListener(ev -> {
            x = usableScreen.x + 40;
            y = floorY();
            fallSpeed = 0;
            downTicks = 0;
            jump = -1;
            arriving = false;
            window.setLocation(x, y);
        });

        JMenuItem quitItem = new JMenuItem("Quit");
        quitItem.addActionListener(ev -> {
            window.dispose();
            System.exit(0);
        });

        menu.add(talkItem);
        menu.add(pauseItem);
        menu.add(sitItem);
        menu.add(laughItem);
        menu.add(cryItem);
        menu.add(tiredItem);
        menu.add(followItem);
        menu.add(danceItem);
        menu.add(moves);
        menu.add(tricks);
        menu.add(activities);
        menu.add(resetItem);
        menu.addSeparator();
        menu.add(quitItem);
        menu.show(this, e.getX(), e.getY());
    }
        private void updatePet() {
        tick++;
        if (downTicks == 0) {   // moods wait until he is back up
            if (laughing > 0) laughing--;
            if (crying > 0) crying--;
            if (sleepy > 0) sleepy--;
        }
        if (happyJumps > 0 && jump < 0 && downTicks == 0) {
            jump = 0;
            happyJumps--;
        }
        if (thinking && tick % 12 == 0) {
            bubbleText.setText("Hmm" + "...".substring(0, 1 + (tick / 12) % 3));
        }

        boolean free = !paused && !dragging && !sitting && laughing == 0 && crying == 0 && sleepy == 0 && !bubble.isVisible() && y >= floorY() && downTicks == 0;
        boolean offstage = x < usableScreen.x || x > right();   // partly out of sight
        boolean music = listener != null && System.currentTimeMillis() - lastSound < 800;
        if (!free) chosenTicks = 0;
        if (!free) activityTicks = 0;
        if (activityTicks > 0) activityTicks--;
        grooving = free && !offstage && !following && jump < 0 && trickTicks == 0 && activityTicks == 0 && (chosenTicks > 0 || music);
        if (chosenTicks > 0) chosenTicks--;
        danceTicks = grooving ? danceTicks + 1 : 0;

        if (!free || grooving || following || jump >= 0 || offstage || arriving || activityTicks > 0) {
            trickTicks = 0;
        } else if (trickTicks > 0) {
            trickTicks--;
        } else if (--nextTrick <= 0) {
            trick = (int) (Math.random() * 3);
            trickTicks = TRICK_TIME;
            nextTrick = 700 + (int) (Math.random() * 700);
        }

        if (free && !grooving && trickTicks > 0 && trick == MOONWALK) {
            // slides backwards while still facing forwards
            x = Math.max(usableScreen.x, Math.min(right(), x - direction * 2));
        } else if (free && !grooving && !(trickTicks > 0 && trick == KNOCK)
                && !(activityTicks > 0 && activity != READ_WALK)) {
            int right = usableScreen.x + usableScreen.width - window.getWidth();
            PointerInfo pointer = MouseInfo.getPointerInfo();

            if (following && pointer != null) {
                int target = pointer.getLocation().x - window.getWidth() / 2;
                target = Math.max(usableScreen.x, Math.min(right, target));
                int gap = target - x;
                atMouse = Math.abs(gap) < 10;

                if (!atMouse) {
                    direction = gap > 0 ? 1 : -1;
                    x += direction * 4;
                    followTicks++;
                    if (followTicks > 300) {   // about 9 seconds of chasing
                        stopActions();
                        sleepy = 200;
                    }
                }
            } else {
                step += activityTicks > 0 ? SPEED * 0.6 : SPEED;   // slower when reading
                x += (int) step * direction;
                step %= 1;

                int left = usableScreen.x;

                // fully off one side: come back in from the other
                if (direction > 0 && x >= left + usableScreen.width) {
                    x = left - window.getWidth();
                    arriving = true;
                } else if (direction < 0 && x <= left - window.getWidth()) {
                    x = left + usableScreen.width;
                    arriving = true;
                }
                if (arriving && (direction > 0 ? x >= left + 80 : x <= right - 80)) {
                    arriving = false;
                    perform();
                }
            }
        }

        // Gravity: if he is above the taskbar, he falls
        if (!dragging) {
            if (y < floorY()) {
                fallSpeed += 1.5;                   // bigger = heavier
                y += (int) fallSpeed;
                if (y >= floorY()) {
                    y = floorY();
                    if (fallSpeed > 15) {   // only a high drop knocks him down
                        stopActions();
                        downTicks = 385;    // about 12 seconds
                        if (!thinking) bubble.setVisible(false);
                    }
                    fallSpeed = 0;
                }
            } else {
                y = floorY();
                fallSpeed = 0;
            }
        } else {
            fallSpeed = 0;
            downTicks = 0;
        }
        if (downTicks > 0) {
            downTicks--;
            if (downTicks == 125 && !thinking) {      // he complains
                String[] complaints = {
                    "Hey! I am a scientist, not a crash test dummy!",
                    "My back! Do you know how old these bones are?",
                    "Gravity works. No need to test it on ME!",
                    "Drop me again and you're my next experiment."
                };
                say(complaints[(int) (Math.random() * complaints.length)], 4000);
            }
        }

        if (!dragging) {
            int height = 0;
            if (jump >= 0) {
                jump++;
                height = (int) (Math.sin(Math.PI * jump / 20) * 80);
                if (jump >= 20) jump = -1;
            }
            if (grooving && danceMove() == HOP) {
                height = (int) (Math.sin(Math.PI * (danceTicks % COUNT) / COUNT) * 22);
            }
            if (trickTicks > 0 && trick == AIRWALK) {   // rise, walk, come down
                height = (int) (70 * Math.min(1, Math.min(trickTicks, TRICK_TIME - trickTicks) / 30.0));
            }
            window.setLocation(x, y - height);
        }

        if (bubble.isVisible()) placeBubble();
        repaint();
    }

    private int right() {
        return usableScreen.x + usableScreen.width - window.getWidth();
    }

    private static final int STEP = 0, HOP = 1, SQUAT = 2, SPIN = 3, FLOSS = 4;

    // A new move every 8 counts. The floss joins in if its pictures exist.
    private int danceMove() {
        if (chosenTicks > 0) return chosenMove;
        return (danceTicks / (COUNT * 8)) % (floss1 != null ? 5 : 4);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC);

        boolean walking = !paused && !dragging && !sitting && laughing == 0 && crying == 0 && sleepy == 0 && !bubble.isVisible() && y >= floorY() && downTicks == 0
                && !(following && atMouse);
        // Change picture every 8 ticks (about a quarter of a second)
        BufferedImage frame = character;
        if (walking) {
            frame = (tick / 8) % 2 == 0 ? walk1 : walk2;
        }
        double turn = 1;        // sideways scale: -1 mirrors, used for spins
        double shift = 0;       // sideways step in pixels
        double dip = 1;         // squat
        if (grooving && !dragging) {
            walking = false;
            frame = character;
            int count = danceTicks / COUNT;
            double part = (danceTicks % COUNT) / (double) COUNT;
            switch (danceMove()) {
                case STEP:
                    frame = count % 2 == 0 ? walk1 : walk2;
                    shift = (count % 2 == 0 ? 8 : -8) * Math.sin(Math.PI * part);
                    break;
                case SQUAT:
                    dip = 1 - 0.12 * Math.sin(Math.PI * part);
                    break;
                case SPIN:
                    if (count % 4 == 3) turn = Math.cos(2 * Math.PI * part);
                    break;
                case FLOSS:
                    int pose = (danceTicks / 8) % 4;
                    frame = pose < 2 ? floss1 : floss2;
                    turn = pose % 2 == 0 ? 1 : -1;
                    break;
                default:        // HOP: the jump itself is done in updatePet
                    break;
            }
        }
        double breathe = walking ? 1 : 1 + Math.sin(tick * 0.08) * 0.01;

        int h = getHeight() - 8;
        if (sitting && !dragging) {
            frame = sit;
            h = (int) (h * 0.68);   // sitting is shorter than standing
        }
        if (laughing > 0 && !dragging) {
            frame = laugh;
            breathe = 1 + Math.abs(Math.sin(tick * 0.8)) * 0.02;   // shake
        }
        if (crying > 0 && !dragging) {
            frame = cry;
            breathe = 1 + Math.sin(tick * 0.3) * 0.012;   // slow sobbing
        }
        if (sleepy > 0 && !dragging) {
            frame = tired;
            breathe = 1 + Math.sin(tick * 0.08) * 0.015;   // heavy breathing
        }
        if (downTicks > 0) {
            frame = character;
            h = getHeight() - 8;
            breathe = 1;
            if (downTicks > 365) {                  // the impact
                frame = crash;
                h = PET_HEIGHT * crash.getHeight() / crash.getWidth();
            } else if (downTicks > 295) {           // lies on the floor
                frame = down;
                h = PET_HEIGHT * down.getHeight() / down.getWidth();
            } else if (downTicks > 255) {           // gets up from one knee
                frame = up;
                h = (int) (h * 0.68);
            } else if (downTicks > 160 && brush1 != null) {   // brushes off dust
                frame = (tick / 6) % 2 == 0 ? brush1 : brush2;
            } else if (downTicks <= 125) {          // complains
                frame = angry;
                breathe = 1 + Math.abs(Math.sin(tick * 0.6)) * 0.02;
            }
        }
        boolean brushing = downTicks <= 255 && downTicks > 160;
        boolean shaking = downTicks <= 160 && downTicks > 125;
        // shadow on the ground: smaller and fainter the higher he is
        int air = Math.max(0, floorY() - window.getY());
        int sw = Math.max(20, 90 - air / 3);
        g.setColor(new Color(0, 0, 0, Math.max(15, 70 - air / 3)));
        g.fillOval(getWidth() / 2 - sw / 2, getHeight() - 10, sw, 10);

        AffineTransform normal = g.getTransform();
        int w = h * frame.getWidth() / frame.getHeight();

        g.translate(getWidth() / 2.0, getHeight() - 2);   // stand on the feet
        if (downTicks > 365) {                           // the ground shakes him
            g.translate(Math.sin(downTicks * 2.5) * 5, 0);
        }
        if (thinking && !dragging) {
            g.rotate(Math.sin(tick * 0.12) * 0.06);      // sway while thinking
        }
        boolean knocking = trickTicks > 0 && trick == KNOCK && !dragging;
        if (knocking) {
            walking = false;
            frame = character;
            if (knock1 != null) frame = trickTicks % 20 < 10 ? knock2 : knock1;   // hit with "knock!"
            breathe = trickTicks % 20 < 5 ? 1.025 : 1;   // lunges at the glass
        }
        if (moon != null && trickTicks > 0 && trick == MOONWALK && !dragging) {
            frame = moon[(tick / 8) % 4];
            breathe = 1;
        }
        boolean busy = activityTicks > 0 && !dragging && downTicks == 0;
        if (busy) {
            walking = false;
            BufferedImage[] pics = acts[activity];
            boolean second;
            if (activity == LISTEN) second = (tick / 15) % 2 == 1;       // sway
            else if (activity == CALL) second = (tick / 45) % 2 == 1;    // gesture
            else if (activity == READ_WALK) second = (tick / 10) % 2 == 1;   // walk
            else second = tick % 100 >= 80;                              // turn a page
            frame = pics[second ? 1 : 0];
            h = getHeight() - 8;
            if (activity == READ_SIT) h = (int) (h * 0.7);
            breathe = 1 + Math.sin(tick * 0.08) * 0.008;
        }
        // the picture may have changed above, so work out its width again
        w = h * frame.getWidth() / frame.getHeight();
        g.translate(shift, 0);
        g.scale(direction * turn, breathe * dip);                     // -1 flips the pet
        if (brushing && brush1 == null) {
            g.rotate(Math.sin(tick * 0.9) * 0.025);      // quick little twists
        }
        if (shaking) {
            // draw the body and head separately so only the head moves
            int neck = (int) (h * 0.19);
            int move = (int) Math.round(Math.sin(tick * 0.9) * 4);
            Graphics2D body = (Graphics2D) g.create();
            body.clipRect(-w, -h + neck, w * 2, h - neck);
            body.drawImage(frame, -w / 2, -h, w, h, null);
            body.dispose();
            Graphics2D head = (Graphics2D) g.create();
            head.clipRect(-w, -h - 5, w * 2, neck + 5);
            head.drawImage(frame, -w / 2 + move, -h, w, h, null);
            head.dispose();
        } else {
            g.drawImage(frame, -w / 2, -h, w, h, null);
        }
        if (knocking && trickTicks % 20 < 10) {
            g.setTransform(normal);
            g.setFont(new Font("Ink Free", Font.BOLD, 24));
            g.setColor(new Color(75, 60, 110));
            g.fillRoundRect(getWidth() - 92, 40, 88, 34, 18, 18);
            g.setColor(Color.WHITE);
            g.drawString("knock!", getWidth() - 82, 64);
        }
        if ((grooving || (busy && activity == LISTEN)) && !dragging) {   // floating music notes
            g.setTransform(normal);
            g.setFont(new Font("Segoe UI Symbol", Font.BOLD, 24));
            for (int i = 0; i < 3; i++) {
                int age = (tick + i * 20) % 60;
                int side = i % 2 == 0 ? 1 : -1;
                int px = getWidth() / 2 + side * (45 + age / 3) - 8;
                g.setColor(new Color(150, 110, 240, 255 - age * 4));
                g.drawString("\u266A", px, 90 - age);
            }
        }
        if (downTicks > 355) {                           // impact dust
            g.setTransform(normal);
            int age = 385 - downTicks;                   // 0 to 30
            g.setColor(new Color(190, 165, 125, 230 - age * 7));
            for (int i = 0; i < 6; i++) {
                int side = i % 2 == 0 ? 1 : -1;
                int px = getWidth() / 2 + side * (25 + i * 8 + age * 2) - 8;
                int py = getHeight() - 18 - (i / 2) * 5 - age / 2;
                g.fillOval(px, py, 12 + age / 3, 10 + age / 4);
            }
        }
        if (brushing) {
            g.setTransform(normal);
            for (int i = 0; i < 10; i++) {               // puffs of dust
                int age = (tick + i * 5) % 20;
                int side = i % 2 == 0 ? 1 : -1;
                int px = getWidth() / 2 + side * (12 + age * 2 + i);
                int py = getHeight() / 2 + (i % 5) * 14 - age;
                int size = 4 + age / 3;
                g.setColor(new Color(190, 165, 125, 230 - age * 10));
                g.fillOval(px, py, size, size);
            }
        }
        g.dispose();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                BufferedImage image = ImageIO.read(new File("character.png"));

                if (image == null) {
                    throw new IOException("character.png is not a supported image.");
                }

                new Pet(image);
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(
                    null,
                    "Could not load character.png.\n"
                        + "Put it beside Pet.java and run the program again.\n\n"
                        + ex.getMessage(),
                    "Desktop pet: image not found",
                    JOptionPane.ERROR_MESSAGE
                );
            }
        });
    }
}