import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;
import java.io.IOException;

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

    private int x;
    private int y;
    private int direction = 1;
    private int tick = 0;
    private boolean dragging = false;
    private boolean paused = false;
    private Point dragOffset;
    private Rectangle usableScreen;

    private Pet(BufferedImage image) {
        this.character = image;

        int petWidth = Math.round(
            PET_HEIGHT * (image.getWidth() / (float) image.getHeight())
        );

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
            public void mouseDragged(MouseEvent e) {
                if (!dragging) return;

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

        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    private void showMenu(MouseEvent e) {
        JPopupMenu menu = new JPopupMenu();

        JMenuItem pauseItem = new JMenuItem(paused ? "Resume" : "Pause");
        pauseItem.addActionListener(ev -> paused = !paused);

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

        menu.add(pauseItem);
        menu.add(resetItem);
        menu.addSeparator();
        menu.add(quitItem);
        menu.show(this, e.getX(), e.getY());
    }

    private void updatePet() {
        tick++;

        if (!paused && !dragging) {
            x += (int) Math.round(SPEED * direction);

            int left = usableScreen.x;
            int right = usableScreen.x + usableScreen.width - getWidth();

            if (x <= left) {
                x = left;
                direction = 1;
            } else if (x >= right) {
                x = right;
                direction = -1;
            }

            window.setLocation(x, y);
        }

        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);

        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(
            RenderingHints.KEY_INTERPOLATION,
            RenderingHints.VALUE_INTERPOLATION_BICUBIC
        );
        g.setRenderingHint(
            RenderingHints.KEY_RENDERING,
            RenderingHints.VALUE_RENDER_QUALITY
        );
        g.setRenderingHint(
            RenderingHints.KEY_ANTIALIASING,
            RenderingHints.VALUE_ANTIALIAS_ON
        );

        // A subtle idle bob. The character artwork itself remains unchanged.
        double bob = dragging ? 0 : Math.sin(tick * 0.10) * 2.2;

        int drawWidth = getWidth();
        int drawHeight = getHeight();
        int drawY = (int) Math.round(bob);

        if (direction == 1) {
            g.drawImage(character, 0, drawY, drawWidth, drawHeight, null);
        } else {
            // Mirror the artwork so the character faces the direction of travel.
            g.drawImage(
                character,
                drawWidth, drawY, 0, drawY + drawHeight,
                0, 0, character.getWidth(), character.getHeight(),
                null
            );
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
