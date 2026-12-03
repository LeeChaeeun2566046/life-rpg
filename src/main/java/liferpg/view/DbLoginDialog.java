package liferpg.view;

import java.awt.GridLayout;
import java.util.Properties;

import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/**
 * 앱 시작 시 DB 접속 정보(사용자, 비밀번호, 주소)를 입력받는 창.
 * 화면 역할만 하고, 실제 연결은 DatabaseConnector가 담당한다.
 */
public class DbLoginDialog {

	/** 입력 결과 */
	public record Result(String user, String password, String url) {}

	private final JTextField userField;
	private final JPasswordField passwordField;
	private final JTextField urlField;

	public DbLoginDialog(Properties defaults) {
		userField = new JTextField(defaults.getProperty("user", "root"), 20);
		passwordField = new JPasswordField(defaults.getProperty("password", ""), 20);
		urlField = new JTextField(defaults.getProperty("url", ""), 30);
	}

	/**
	 * 창을 띄워 입력받는다.
	 * @param message 창 위쪽에 보여줄 안내 문구 (연결 실패 시 오류 안내 등)
	 * @return 입력값, 취소하면 null
	 */
	public Result show(String message) {
		JPanel panel = new JPanel(new GridLayout(0, 1, 0, 4));
		panel.add(new JLabel(message));
		panel.add(new JLabel("사용자"));
		panel.add(userField);
		panel.add(new JLabel("비밀번호"));
		panel.add(passwordField);
		panel.add(new JLabel("DB 주소"));
		panel.add(urlField);

		// 창이 뜨면 비밀번호 칸에 바로 입력할 수 있게
		passwordField.addAncestorListener(new javax.swing.event.AncestorListener() {
			public void ancestorAdded(javax.swing.event.AncestorEvent e) { passwordField.requestFocusInWindow(); }
			public void ancestorRemoved(javax.swing.event.AncestorEvent e) {}
			public void ancestorMoved(javax.swing.event.AncestorEvent e) {}
		});

		int result = JOptionPane.showConfirmDialog(null, panel, "DB 연결",
				JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
		if (result != JOptionPane.OK_OPTION) {
			return null;
		}
		return new Result(userField.getText().trim(),
				new String(passwordField.getPassword()),
				urlField.getText().trim());
	}
}
