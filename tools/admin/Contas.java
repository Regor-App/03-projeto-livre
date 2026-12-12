// Regor | Painel administrativo local, exclusivo para operadores do banco.
// JDK 21 e driver PostgreSQL JDBC no classpath. Execute na estação administrativa:
// java -cp postgresql.jar tools/admin/Contas.java
// Configure REGOR_ADMIN_JDBC_URL (jdbc:postgresql://host:5432/postgres?sslmode=verify-full),
// REGOR_ADMIN_USER e REGOR_ADMIN_PASSWORD no ambiente do processo.
// Use uma função dedicada de leitura com acesso apenas às colunas consultadas,
// inclusive às linhas de profiles necessárias sob RLS. Nunca distribua credenciais no desktop.
import java.awt.*;
import java.sql.*;
import java.util.Objects;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class Contas {
    static final int LIMIT = 40;
    static final String SQL = """
        SELECT u.id, p.display_name, p.username, u.email_confirmed_at IS NOT NULL,
               (u.created_at AT TIME ZONE 'UTC')::date
        FROM auth.users u LEFT JOIN public.profiles p ON p.id = u.id
        WHERE u.deleted_at IS NULL AND u.email IS NOT NULL
          AND (strpos(lower(coalesce(p.display_name,'')),lower(?)) > 0
            OR strpos(lower(coalesce(p.username,'')),lower(?)) > 0
            OR u.id::text = lower(?))
          AND (? = 0 OR (u.email_confirmed_at IS NOT NULL) = ?)
        ORDER BY u.created_at DESC, u.id
        LIMIT ? OFFSET ?
        """;

    final JTextField search = new JTextField(20);
    final JComboBox<String> filter = new JComboBox<>(new String[]{
        "Todos os e-mails", "Confirmados", "Pendentes"});
    final JButton refresh = new JButton("Consultar");
    final JButton back = new JButton("Anterior");
    final JButton next = new JButton("Próxima");
    final JLabel status = new JLabel();
    final DefaultTableModel rows = new DefaultTableModel(
        new String[]{"Nome", "Usuário", "E-mail", "Cadastro (UTC)", "ID da conta"}, 0) {
        public boolean isCellEditable(int row, int col) { return false; }
    };
    int page;
    String query;
    int mode;

    static String env(String key) {
        return Objects.requireNonNull(System.getenv(key), key);
    }

    static java.util.List<Object[]> read(String term, int mode, int page) throws SQLException {
        var data = new java.util.ArrayList<Object[]>();
        DriverManager.setLoginTimeout(10);
        try (var db = DriverManager.getConnection(env("REGOR_ADMIN_JDBC_URL"),
                env("REGOR_ADMIN_USER"), env("REGOR_ADMIN_PASSWORD"))) {
            db.setReadOnly(true);
            try (var statement = db.prepareStatement(SQL)) {
                statement.setQueryTimeout(12);
                for (int i = 1; i <= 3; i++) statement.setString(i, term);
                statement.setInt(4, mode);
                statement.setBoolean(5, mode == 1);
                statement.setInt(6, LIMIT + 1);
                statement.setLong(7, (long) page * LIMIT);
                try (var result = statement.executeQuery()) {
                    while (result.next()) {
                        data.add(new Object[]{result.getString(2), result.getString(3),
                            result.getBoolean(4) ? "Confirmado" : "Pendente",
                            result.getString(5), result.getString(1)});
                    }
                }
            }
        }
        return data;
    }

    void load(int target) {
        if (!refresh.isEnabled()) return;
        if (target == 0) {
            query = search.getText().strip();
            mode = filter.getSelectedIndex();
        }
        rows.setRowCount(0);
        for (var control : new JComponent[]{search, filter, refresh, back, next})
            control.setEnabled(false);
        status.setText("Consultando contas…");
        new SwingWorker<java.util.List<Object[]>, Void>() {
            protected java.util.List<Object[]> doInBackground() throws SQLException {
                return read(query, mode, target);
            }
            protected void done() {
                try {
                    var data = get();
                    page = target;
                    data.stream().limit(LIMIT).forEach(rows::addRow);
                    status.setText("Página " + (page + 1) + "   •   " +
                        (data.isEmpty() ? "Nenhuma conta encontrada" : rows.getRowCount() + " nesta página"));
                    back.setEnabled(page > 0);
                    next.setEnabled(data.size() > LIMIT);
                } catch (Exception error) {
                    status.setText("Falha na consulta. Confira driver JDBC, conexão e permissões de leitura.");
                } finally {
                    for (var control : new JComponent[]{search, filter, refresh})
                        control.setEnabled(true);
                }
            }
        }.execute();
    }

    void show() {
        var frame = new JFrame("Regor  /  Administração");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        var panel = new JPanel(new BorderLayout(0, 14));
        panel.setBorder(BorderFactory.createEmptyBorder(22, 24, 18, 24));
        var header = new JPanel(new GridLayout(2, 1));
        var title = new JLabel("Contas   /   Confirmação de e-mail");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 23f));
        title.setForeground(new Color(38, 69, 128));
        header.add(title);
        var controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(new JLabel("Nome, usuário ou ID"));
        controls.add(search);
        controls.add(filter);
        controls.add(refresh);
        header.add(controls);
        panel.add(header, BorderLayout.NORTH);
        var table = new JTable(rows);
        table.setDefaultRenderer(Object.class, new javax.swing.table.DefaultTableCellRenderer() {
            { putClientProperty("html.disable", Boolean.TRUE); }
        });
        table.setRowHeight(32);
        table.getColumnModel().getColumn(4).setPreferredWidth(300);
        table.getTableHeader().setReorderingAllowed(false);
        panel.add(new JScrollPane(table));
        var footer = new JPanel(new BorderLayout());
        footer.add(status, BorderLayout.WEST);
        var buttons = new JPanel();
        buttons.add(back);
        buttons.add(next);
        footer.add(buttons, BorderLayout.EAST);
        panel.add(footer, BorderLayout.SOUTH);
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { reset(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { reset(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { reset(); }
            void reset() {
                back.setEnabled(false);
                next.setEnabled(false);
                rows.setRowCount(0);
                status.setText("Pressione Enter para consultar.");
            }
        });
        refresh.addActionListener(e -> load(0));
        search.addActionListener(e -> load(0));
        filter.addActionListener(e -> load(0));
        back.addActionListener(e -> load(page - 1));
        next.addActionListener(e -> load(page + 1));
        frame.setContentPane(panel);
        frame.setMinimumSize(new Dimension(900, 420));
        frame.setSize(1080, 640);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        load(0);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Contas().show());
    }
}
