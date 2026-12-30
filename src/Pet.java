import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

/** Stage 1: Doc Fizz appears, waddles and blinks. Right-click him to quit. */
public class Pet extends JPanel {
    private static final int SIZE = 120;
    private static final int SPEED = 2;

    private final JWindow window = new JWindow();
    private int x = 0;
    private int y;
    private int direction = 1;   // 1 = right, -1 = left
    private int tick = 0;

    private Pet() {
        setOpaque(false);
        setPreferredSize(new Dimension(SIZE, SIZE));

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (SwingUtilities.isRightMouseButton(e)) System.exit(0);
            }
        });

        window.setBackground(new Color(0, 0, 0, 0));
        window.setAlwaysOnTop(true);
        window.add(this);
        window.pack();

        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        y = screen.y + screen.height - SIZE;   // stand on the taskbar
        window.setLocation(x, y);
        window.setVisible(true);

        new Timer(30, e -> step(screen)).start();
    }

    private void step(Rectangle screen) {
        tick++;
        x += SPEED * direction;
        if (x <= screen.x) direction = 1;
        if (x >= screen.x + screen.width - SIZE) direction = -1;
        window.setLocation(x, y);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int bob = (tick / 8) % 2 == 0 ? 0 : 4;   // waddle

        // feet
        g2.setColor(new Color(60, 45, 35));
        g2.fillOval(32, 102 - bob, 24, 14);
        g2.fillOval(64, 98 + bob, 24, 14);

        // wild hair
        g2.setColor(new Color(190, 225, 235));
        int[] hx = {18, 8, 32, 30, 60, 78, 92, 112, 102};
        int[] hy = {60, 32, 34, 6, 22, 4, 30, 34, 62};
        g2.fillPolygon(hx, hy, hx.length);

        // body
        g2.setColor(new Color(150, 205, 140));
        g2.fillOval(25, 22 + bob, 70, 80);

        // eyes: blink now and then, pupils look where he walks
        boolean blink = tick % 100 < 5;
        for (int ex : new int[]{38, 62}) {
            g2.setColor(Color.WHITE);
            g2.fillOval(ex, 42 + bob, 20, blink ? 3 : 20);
            if (!blink) {
                g2.setColor(Color.BLACK);
                g2.fillOval(ex + 7 + 4 * direction, 49 + bob, 6, 6);
            }
        }

        // unimpressed eyebrow and mouth
        g2.setColor(new Color(60, 45, 35));
        g2.setStroke(new BasicStroke(4));
        g2.drawLine(36, 39 + bob, 84, 37 + bob);
        g2.drawLine(48, 78 + bob, 72, 74 + bob);

        g2.dispose();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Pet::new);
    }
}