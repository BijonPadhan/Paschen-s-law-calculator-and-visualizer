
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.text.DecimalFormat;

/**
 * Paschen's Law GUI
 *
 * Notes:
 * - Formula used: V = (B * pd) / ( ln(A*pd) - ln( ln(1 + 1/γ) ) )
 * - Make sure units of pressure (p), distance (d), and constants A,B match.
 *
 */
public class PaschenGUI extends JFrame {
    // UI components
    private JComboBox<String> gasCombo;
    private JTextField fieldP, fieldD, fieldA, fieldB, fieldGamma;
    private JButton calcButton, plotButton;
    private JLabel resultLabel, statusLabel;
    private PlotPanel plotPanel;

    // Default presets (editable by user)
    private static class GasPreset {
        final String name;
        final double A, B, gamma;
        GasPreset(String name, double A, double B, double gamma) {
            this.name = name; this.A=A; this.B=B; this.gamma=gamma;
        }
        public String toString(){ return name; }
    }

    private GasPreset[] presets = new GasPreset[] {
        // NOTE: these are example/default presets. User can edit A,B,gamma in UI to exact values/units they want.
        new GasPreset("Air (default)", 15.0, 365.0, 0.01),   // typical order-of-magnitude values; unit consistency required
        new GasPreset("Nitrogen (N2)", 11.0, 342.0, 0.02),
        new GasPreset("Argon (Ar)", 11.5, 180.0, 0.01)
    };

    public PaschenGUI() {
        super("Paschen's Law Calculator & Visualizer");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(920, 620);
        setLocationRelativeTo(null);
        initComponents();
    }

    private void initComponents() {
        JPanel left = new JPanel();
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setPreferredSize(new Dimension(360, 0));
        left.setBorder(BorderFactory.createEmptyBorder(10,10,10,10));

        // Gas selection + preset editing
        JPanel gasPanel = new JPanel(new GridBagLayout());
        gasPanel.setBorder(BorderFactory.createTitledBorder("Gas / constants (editable)"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4,4,4,4); gbc.anchor = GridBagConstraints.WEST;

        gasCombo = new JComboBox<>();
        for (GasPreset gp : presets) gasCombo.addItem(gp.name);
        gasCombo.setSelectedIndex(0);
        gasCombo.addActionListener(e -> loadPreset(gasCombo.getSelectedIndex()));

        fieldA = new JTextField(10);
        fieldB = new JTextField(10);
        fieldGamma = new JTextField(10);

        // Labels + fields
        gbc.gridx = 0; gbc.gridy = 0; gasPanel.add(new JLabel("Gas preset:"), gbc);
        gbc.gridx = 1; gasPanel.add(gasCombo, gbc);

        gbc.gridx = 0; gbc.gridy++;
        gasPanel.add(new JLabel("A (units depend) :"), gbc);
        gbc.gridx = 1; gasPanel.add(fieldA, gbc);

        gbc.gridx = 0; gbc.gridy++;
        gasPanel.add(new JLabel("B (units depend) :"), gbc);
        gbc.gridx = 1; gasPanel.add(fieldB, gbc);

        gbc.gridx = 0; gbc.gridy++;
        gasPanel.add(new JLabel("γ (gamma) :"), gbc);
        gbc.gridx = 1; gasPanel.add(fieldGamma, gbc);

        left.add(gasPanel);

        // Pressure & distance
        JPanel pdPanel = new JPanel(new GridBagLayout());
        pdPanel.setBorder(BorderFactory.createTitledBorder("Inputs (units must match constants)"));

        fieldP = new JTextField(10); // pressure
        fieldD = new JTextField(10); // distance

        gbc.gridx = 0; gbc.gridy = 0;
        pdPanel.add(new JLabel("Pressure p :"), gbc);
        gbc.gridx = 1; pdPanel.add(fieldP, gbc);
        gbc.gridx = 2; pdPanel.add(new JLabel("(e.g., Torr)"), gbc);

        gbc.gridx = 0; gbc.gridy++;
        pdPanel.add(new JLabel("Distance d :"), gbc);
        gbc.gridx = 1; pdPanel.add(fieldD, gbc);
        gbc.gridx = 2; pdPanel.add(new JLabel("(e.g., cm)"), gbc);

        left.add(pdPanel);

        // Buttons and result
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        calcButton = new JButton("Calculate V");
        plotButton = new JButton("Plot V vs pd");
        actions.add(calcButton);
        actions.add(plotButton);
        left.add(actions);

        resultLabel = new JLabel("V = ---  (kV)");
        resultLabel.setFont(resultLabel.getFont().deriveFont(Font.BOLD, 14f));
        left.add(Box.createVerticalStrut(8));
        left.add(resultLabel);

        // Status
        statusLabel = new JLabel("Enter values and press Calculate.");
        statusLabel.setForeground(Color.BLUE);
        left.add(Box.createVerticalGlue());
        left.add(statusLabel);

        // Right: plotting area
        plotPanel = new PlotPanel();
        plotPanel.setPreferredSize(new Dimension(540, 540));
        plotPanel.setBorder(BorderFactory.createTitledBorder("Plot: Breakdown Voltage V vs (pd)"));

        // Put together
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(left, BorderLayout.WEST);
        getContentPane().add(plotPanel, BorderLayout.CENTER);

        // Load preset values initially
        loadPreset(0);

        // Listeners
        calcButton.addActionListener(e -> calculateAndPlotSinglePoint());
        plotButton.addActionListener(e -> plotFullCurve());
    }

    private void loadPreset(int idx) {
        if (idx < 0 || idx >= presets.length) return;
        GasPreset p = presets[idx];
        fieldA.setText(Double.toString(p.A));
        fieldB.setText(Double.toString(p.B));
        fieldGamma.setText(Double.toString(p.gamma));
    }

    private void calculateAndPlotSinglePoint() {
        try {
            double p = Double.parseDouble(fieldP.getText().trim());
            double d = Double.parseDouble(fieldD.getText().trim());
            double A = Double.parseDouble(fieldA.getText().trim());
            double B = Double.parseDouble(fieldB.getText().trim());
            double gamma = Double.parseDouble(fieldGamma.getText().trim());

            double pd = p * d;
            double V = computePaschenVoltage(pd, A, B, gamma);
            DecimalFormat df = new DecimalFormat("#.######");
            resultLabel.setText("V = " + df.format(V/1000.0) + " kV   (" + df.format(V) + " V)");
            statusLabel.setText(String.format("Calculated for pd=%.6g (p=%g, d=%g).", pd, p, d));

            // Tell plot panel about last point and draw curve around it
            plotPanel.setLastPoint(pd, V, A, B, gamma);
            plotPanel.repaint();

        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Please enter numeric values for p, d, A, B, and gamma.", "Input error", JOptionPane.ERROR_MESSAGE);
        } catch (ArithmeticException ex) {
            JOptionPane.showMessageDialog(this, "Math error: " + ex.getMessage(), "Computation error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void plotFullCurve() {
        try {
            double A = Double.parseDouble(fieldA.getText().trim());
            double B = Double.parseDouble(fieldB.getText().trim());
            double gamma = Double.parseDouble(fieldGamma.getText().trim());

            plotPanel.setFullCurve(A, B, gamma);
            plotPanel.repaint();
            statusLabel.setText("Plotted full curve for current A,B,γ settings.");
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Please enter numeric values for A,B, and gamma.", "Input error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Compute Paschen voltage for given pd, A, B, gamma.
     * Throws ArithmeticException if logarithm domain invalid.
     */
    public static double computePaschenVoltage(double pd, double A, double B, double gamma) {
        if (pd <= 0) throw new ArithmeticException("pd must be positive.");
        double Apd = A * pd;
        if (Apd <= 1e-300) throw new ArithmeticException("A*pd too small or non-positive.");
        double inner = Math.log(1.0 + 1.0 / gamma);
        double denom = Math.log(Apd) - Math.log(inner);
        if (denom <= 0) throw new ArithmeticException("Denominator non-positive (invalid pd/A/gamma combination).");
        return (B * pd) / denom;
    }

    // Plotting panel (simple custom plot)
    private static class PlotPanel extends JPanel {
        private Double lastPd = null, lastV = null;
        private double A=15, B=365, gamma=0.01;
        private boolean fullCurve = false;

        void setLastPoint(double pd, double V, double A, double B, double gamma) {
            this.lastPd = pd;
            this.lastV = V;
            this.A = A; this.B = B; this.gamma = gamma;
            this.fullCurve = false;
        }

        void setFullCurve(double A, double B, double gamma) {
            this.lastPd = null;
            this.A = A; this.B = B; this.gamma = gamma;
            this.fullCurve = true;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth(), h = getHeight();
            g2.setColor(Color.WHITE);
            g2.fillRect(0,0,w,h);

            // margins
            int ml = 60, mr = 20, mt = 20, mb = 60;
            int pw = w - ml - mr, ph = h - mt - mb;
            if (pw <= 0 || ph <= 0) return;

            // Axes
            g2.setColor(Color.BLACK);
            g2.drawRect(ml, mt, pw, ph);
            g2.drawString("pd (pressure × distance)", ml + pw/2 - 50, h - 10);
            AffineTransform old = g2.getTransform();
            g2.rotate(-Math.PI/2);
            g2.drawString("Breakdown Voltage V (V)", -mt - ph/2 - 40, 18);
            g2.setTransform(old);

            // Choose pd range (log scale)
            double pdMin = 1e-3, pdMax = 1e3; // pd units flexible
            if (lastPd != null) {
                // center around lastPd
                pdMin = Math.max(1e-4, lastPd / 100.0);
                pdMax = lastPd * 100.0;
            }

            // Precompute points (log-spaced)
            int N = pw; // one pixel per sample roughly
            double[] pdVals = new double[N];
            double[] vVals = new double[N];
            double logMin = Math.log10(pdMin), logMax = Math.log10(pdMax);
            double vMin = Double.POSITIVE_INFINITY, vMax = Double.NEGATIVE_INFINITY;
            for (int i=0;i<N;i++) {
                double t = (double)i/(N-1);
                double pd = Math.pow(10, logMin + t*(logMax-logMin));
                pdVals[i] = pd;
                try {
                    double v = computePaschenVoltage(pd, A, B, gamma);
                    vVals[i] = v;
                    if (!Double.isNaN(v) && !Double.isInfinite(v)) {
                        vMin = Math.min(vMin, v);
                        vMax = Math.max(vMax, v);
                    } else {
                        vVals[i] = Double.NaN;
                    }
                } catch (Exception ex) {
                    vVals[i] = Double.NaN;
                }
            }

            // If vMin/vMax invalid, set defaults
            if (!(vMin < vMax)) { vMin = 1; vMax = 1e5; }

            // Add margin in V
            vMin = vMin*0.8;
            vMax = vMax*1.2;

            // Draw curve
            g2.setStroke(new BasicStroke(2f));
            g2.setColor(new Color(50,100,200));
            int prevX=-1, prevY=-1;
            for (int i=0;i<N;i++) {
                if (Double.isNaN(vVals[i])) { prevX = -1; prevY = -1; continue; }
                double pd = pdVals[i];
                double v = vVals[i];
                // map pd (log) to x
                double tx = (Math.log10(pd) - logMin) / (logMax - logMin);
                int x = ml + (int) Math.round(tx * pw);
                // map v (linear) to y
                double ty = (v - vMin) / (vMax - vMin);
                int y = mt + ph - (int) Math.round(ty * ph);
                if (prevX != -1) {
                    g2.drawLine(prevX, prevY, x, y);
                }
                prevX = x; prevY = y;
            }

            // Draw ticks on x (pd) with powers of 10
            g2.setColor(Color.BLACK);
            g2.setFont(g2.getFont().deriveFont(11f));
            for (int exp = (int)Math.floor(logMin); exp <= (int)Math.ceil(logMax); exp++) {
                double pdTick = Math.pow(10, exp);
                double tx = (Math.log10(pdTick) - logMin) / (logMax - logMin);
                if (tx < 0 || tx > 1) continue;
                int x = ml + (int)Math.round(tx * pw);
                g2.drawLine(x, mt + ph, x, mt + ph + 6);
                String lbl = String.format("1e%d", exp);
                int strw = g2.getFontMetrics().stringWidth(lbl);
                g2.drawString(lbl, x - strw/2, mt + ph + 20);
            }

            // Draw ticks on y (voltage) - choose nice linear ticks
            int yTicks = 6;
            for (int i=0;i<=yTicks;i++) {
                double ty = (double)i / yTicks;
                double vTick = vMin + (vMax - vMin) * ty;
                int y = mt + ph - (int)Math.round(ty * ph);
                g2.drawLine(ml-6, y, ml, y);
                String lbl = niceNumber(vTick);
                int strw = g2.getFontMetrics().stringWidth(lbl);
                g2.drawString(lbl, ml - strw - 10, y + 4);
            }

            // If a single last point present, mark it
            if (lastPd != null && lastV != null) {
                double tx = (Math.log10(lastPd) - logMin) / (logMax - logMin);
                if (tx >= 0 && tx <= 1) {
                    int x = ml + (int) Math.round(tx * pw);
                    double ty = (lastV - vMin) / (vMax - vMin);
                    int y = mt + ph - (int) Math.round(ty * ph);
                    g2.setColor(Color.RED);
                    g2.setStroke(new BasicStroke(2f));
                    g2.fill(new Ellipse2D.Double(x-5, y-5, 10, 10));
                    g2.setColor(Color.BLACK);
                    String lbl = String.format("pd=%.4g, V=%.4g V", lastPd, lastV);
                    g2.drawString(lbl, x+8, y-8);
                }
            }

            // Footer with constants
            g2.setColor(Color.DARK_GRAY);
            String foot = String.format("A=%.6g   B=%.6g   γ=%.6g", A, B, gamma);
            g2.drawString(foot, ml+4, h - mb/2);

            g2.dispose();
        }

        private String niceNumber(double v) {
            if (v <= 0) return "0";
            double[] scales = {1e-9,1e-6,1e-3,1,1e3,1e6,1e9};
            String[] suffix = {"n","μ","m","","k","M","G"};
            int idx = 0;
            double val = v;
            for (int i=0;i<scales.length;i++){
                if (v >= scales[i]) idx = i;
            }
            // find appropriate index by magnitude
            idx = 3; // default (units)
            double mag = Math.log10(v);
            int power = (int)Math.floor(mag/3);
            power = Math.max(-3, Math.min(3, power));
            double scaled = v / Math.pow(1000, power);
            String sfx = "";
            switch(power) {
                case -3: sfx = "n"; break;
                case -2: sfx = "μ"; break; // approximate mapping
                case -1: sfx = "m"; break;
                case 0: sfx = ""; break;
                case 1: sfx = "k"; break;
                case 2: sfx = "M"; break;
                case 3: sfx = "G"; break;
            }
            return String.format("%.3g%s", scaled, sfx);
        }
    }

    public static void main(String[] args) {
        // Run on Event Dispatch Thread
        SwingUtilities.invokeLater(() -> {
            PaschenGUI app = new PaschenGUI();
            app.setVisible(true);

            // Pre-fill example inputs
            app.fieldP.setText("760"); // e.g., Torr (1 atm ~ 760 Torr)
            app.fieldD.setText("0.01"); // cm (0.1 mm)
            app.statusLabel.setText("Example: p=760 Torr, d=0.01 cm (=> pd=7.6 Torr·cm). Adjust A/B/gamma units accordingly.");
        });
    }
}
