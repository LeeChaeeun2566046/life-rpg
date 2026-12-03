package liferpg;

import java.awt.CardLayout;
import java.io.IOException;
import java.sql.SQLException;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import liferpg.connector.DatabaseConnector;
import liferpg.connector.SchemaInitializer;
import liferpg.controller.ListController;
import liferpg.controller.MainController;
import liferpg.dao.QuestDao;
import liferpg.dao.QuestsetDao;
import liferpg.dao.UserDao;
import liferpg.model.User;
import liferpg.service.ExpService;
import liferpg.service.QuestService;
import liferpg.view.DbLoginDialog;
import liferpg.view.ListScreen;
import liferpg.view.MainScreen;

/**
 * 프로그램 시작점.
 * 아래 계층부터 차례로 만들어서 위 계층에 넣어 준다(생성자 주입).
 * DB 연결 → DAO → Service → Controller → View
 */
public class Main {

	public static void main(String[] args) {
		SwingUtilities.invokeLater(Main::start);
	}

	private static void start() {
		// 0. DB 접속 정보 입력 (매번 입력, 파일에 저장하지 않음)
		if (!connectDatabase()) {
			return; // 취소
		}

		// 1. DAO (DB와 직접 통신)
		DatabaseConnector connector = new DatabaseConnector();
		UserDao userDao = new UserDao(connector);
		QuestDao questDao = new QuestDao(connector);
		QuestsetDao questsetDao = new QuestsetDao(connector);

		// 2. Service (비즈니스 로직)
		ExpService expService = new ExpService();
		QuestService questService = new QuestService(questDao, questsetDao, userDao, expService);

		// 3. 유저 불러오기 (없으면 새로 생성) - 껐다 켜도 레벨/EXP/퀘스트 유지
		User user = loadUser(questService);
		if (user == null) {
			return; // 취소했거나 DB 오류
		}

		// 4. Controller
		MainController mainController = new MainController(user, expService, questService);
		ListController listController = new ListController(user, expService, questService);

		// 5. View (화면은 한 번만 만들고 CardLayout으로 전환)
		JFrame frame = new JFrame("내 인생 RPG");
		CardLayout layout = new CardLayout();
		JPanel screens = new JPanel(layout);

		Runnable showList = () -> layout.show(screens, "list");
		MainScreen mainScreen = new MainScreen(mainController, showList);
		Runnable showMain = () -> {
			mainScreen.refresh();
			layout.show(screens, "main");
		};
		ListScreen listScreen = new ListScreen(listController, showMain);

		screens.add(mainScreen, "main");
		screens.add(listScreen, "list");

		frame.setContentPane(screens);
		frame.setSize(1000, 600);
		frame.setLocationRelativeTo(null);
		frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		frame.setVisible(true);
	}

	// DB 연결 창을 띄워 연결될 때까지 입력받는다. 취소하면 false
	private static boolean connectDatabase() {
		DbLoginDialog dialog = new DbLoginDialog(DatabaseConnector.loadDefaults());
		String message = "MariaDB 접속 정보를 입력하세요.";
		while (true) {
			DbLoginDialog.Result input = dialog.show(message);
			if (input == null) {
				return false; // 취소
			}
			if (DatabaseConnector.configure(input.user(), input.password(), input.url())) {
				return prepareSchema();
			}
			message = "연결에 실패했습니다. 비밀번호와 MariaDB 실행 여부를 확인하세요.";
		}
	}

	// 테이블이 없으면 schema.sql로 자동 생성 (처음 실행할 때 한 번)
	private static boolean prepareSchema() {
		try {
			SchemaInitializer.Result result = SchemaInitializer.initializeIfNeeded();
			if (result == SchemaInitializer.Result.CREATED) {
				JOptionPane.showMessageDialog(null, "처음 실행이라 데이터베이스를 새로 만들었습니다.");
			}
			return true;
		} catch (IOException | SQLException e) {
			e.printStackTrace();
			JOptionPane.showMessageDialog(null, "데이터베이스를 준비하지 못했습니다.\n\n" + e.getMessage(),
					"오류", JOptionPane.ERROR_MESSAGE);
			return false;
		}
	}

	// 닉네임을 입력받아 DB에서 유저를 불러온다. 취소하거나 실패하면 null
	private static User loadUser(QuestService questService) {
		while (true) {
			String nickname = JOptionPane.showInputDialog(null, "닉네임을 입력하세요.", "내 인생 RPG",
					JOptionPane.QUESTION_MESSAGE);
			if (nickname == null) {
				return null; // 취소
			}
			try {
				return questService.loadOrCreateUser(nickname);
			} catch (IllegalArgumentException e) {
				JOptionPane.showMessageDialog(null, e.getMessage()); // 빈 닉네임 등 → 다시 입력
			} catch (IOException | RuntimeException e) {
				e.printStackTrace();
				JOptionPane.showMessageDialog(null,
						"DB에서 유저를 불러오지 못했습니다.\nschema.sql로 테이블을 만들었는지 확인하세요.\n\n" + e.getMessage(),
						"오류", JOptionPane.ERROR_MESSAGE);
				return null;
			}
		}
	}
}
