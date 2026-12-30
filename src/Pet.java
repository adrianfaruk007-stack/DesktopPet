import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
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

    private int x;
    private int y;
    private int direction = 1;
    private int tick = 0;
    private int jump = -1;   // -1 means not jumping
    private boolean dragging = false;
    private boolean following = false;
    private boolean atMouse = false;
    private int followTicks = 0;
    private int clicks = 0;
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
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(null, "Could not load walk1.png, walk2.png, sit.png, laugh.png, cry.png or tired.png");
            System.exit(1);
        }

        // Make the window wide enough for the widest picture
        double widest = 0;
        for (BufferedImage pic : new BufferedImage[]{image, walk1, walk2, laugh, cry, tired}) {
            widest = Math.max(widest, pic.getWidth() / (double) pic.getHeight());
        }
        widest = Math.max(widest, 0.68 * sit.getWidth() / sit.getHeight());
        int petWidth = (int) Math.ceil(PET_HEIGHT * widest) + 20;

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
                    paused = true;
                    dragOffset = e.getPoint();
                }
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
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
                    paused = false;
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
        laughing = 0;
        crying = 0;
        sleepy = 0;
        jump = -1;
        sitting = false;
        paused = false;
        following = false;
        atMouse = false;
        happyJumps = 0;
    }

    // ----- The brain: talks to Ollama on this laptop -----
    private void talk() {
        String message = JOptionPane.showInputDialog(null, "Say something to him:");
        if (message == null || message.trim().isEmpty()) return;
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
                    say("My brain is offline. Is Ollama running?", 8000);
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
        if (q.matches("(?s).*\\b(happy|great|won|passed|love|jump)\\b.*")) return "happy";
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

    private void showMenu(MouseEvent e) {
        JPopupMenu menu = new JPopupMenu();

        JMenuItem pauseItem = new JMenuItem(paused ? "Resume" : "Pause");
        pauseItem.addActionListener(ev -> paused = !paused);

        JMenuItem sitItem = new JMenuItem(sitting ? "Stand up" : "Sit");
        sitItem.addActionListener(ev -> {
            sitting = !sitting;
            laughing = 0;
            crying = 0;
            sleepy = 0;
            paused = false;
            jump = -1;
        });

        JMenuItem laughItem = new JMenuItem("Laugh");
        laughItem.addActionListener(ev -> {
            laughing = 200;   // about 6 seconds
            crying = 0;
            sleepy = 0;
            sitting = false;
            paused = false;
            jump = -1;
        });

        JMenuItem cryItem = new JMenuItem("Cry");
        cryItem.addActionListener(ev -> {
            crying = 200;     // about 6 seconds
            laughing = 0;
            sleepy = 0;
            sitting = false;
            paused = false;
            jump = -1;
        });

        JMenuItem tiredItem = new JMenuItem("Tired");
        tiredItem.addActionListener(ev -> {
            sleepy = 200;     // about 6 seconds
            laughing = 0;
            crying = 0;
            sitting = false;
            paused = false;
            jump = -1;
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

        JMenuItem resetItem = new JMenuItem("Return to taskbar");
        resetItem.addActionListener(ev -> {
            x = usableScreen.x + 40;
            y = usableScreen.y + usableScreen.height - PET_HEIGHT;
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
        menu.add(resetItem);
        menu.addSeparator();
        menu.add(quitItem);
        menu.show(this, e.getX(), e.getY());
    }

    private void updatePet() {
        tick++;
        if (laughing > 0) laughing--;
        if (crying > 0) crying--;
        if (sleepy > 0) sleepy--;
        if (happyJumps > 0 && jump < 0) {
            jump = 0;
            happyJumps--;
        }
        if (thinking && tick % 12 == 0) {
            bubbleText.setText("Hmm" + "...".substring(0, 1 + (tick / 12) % 3));
        }

        if (!paused && !dragging && !sitting && laughing == 0 && crying == 0 && sleepy == 0 && !bubble.isVisible()) {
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
                x += (int) Math.round(SPEED * direction);

                int left = usableScreen.x;

                if (x <= left) {
                    x = left;
                    direction = 1;
                } else if (x >= right) {
                    x = right;
                    direction = -1;
                }
            }
        }

        if (!dragging) {
            int height = 0;
            if (jump >= 0) {
                jump++;
                height = (int) (Math.sin(Math.PI * jump / 20) * 80);
                if (jump >= 20) jump = -1;
            }
            window.setLocation(x, y - height);
        }

        if (bubble.isVisible()) placeBubble();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC);

        boolean walking = !paused && !dragging && !sitting && laughing == 0 && crying == 0 && sleepy == 0 && !bubble.isVisible()
                && !(following && atMouse);
        // Change picture every 8 ticks (about a quarter of a second)
        BufferedImage frame = character;
        if (walking) {
            frame = (tick / 8) % 2 == 0 ? walk1 : walk2;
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
        int w = h * frame.getWidth() / frame.getHeight();

        g.translate(getWidth() / 2.0, getHeight() - 2);  // pivot at feet
        if (thinking && !dragging) {
            g.rotate(Math.sin(tick * 0.12) * 0.06);      // sway while thinking
        }
        g.scale(direction, breathe);                     // -1 flips the pet
        g.drawImage(frame, -w / 2, -h, w, h, null);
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
                    "Could not load character.png.\\n"
                        + "Put it beside Pet.java and run the program again.\\n\\n"
                        + ex.getMessage(),
                    "Desktop pet: image not found",
                    JOptionPane.ERROR_MESSAGE
                );
            }
        });
    }
}