package liferpg;

import java.awt.CardLayout;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import liferpg.controller.ListController;
import liferpg.controller.MainController;
import liferpg.model.User;
import liferpg.service.ExpService;
import liferpg.view.ListScreen;
import liferpg.view.MainScreen;

/**
 * 프로그램 시작점
 */
public class Main {

	public static void main(String[] args) {
		SwingUtilities.invokeLater(() -> {
			JFrame frame = new JFrame("내 인생 RPG");
			User user = new User();
			ExpService expService = new ExpService();
			MainController controller = new MainController(user, expService);
			ListController listController = new ListController(user, expService);
			CardLayout layout = new CardLayout();
			JPanel screens = new JPanel(layout);
			Runnable showList = () -> layout.show(screens, "list");
			MainScreen mainScreen = new MainScreen(controller, showList);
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
		});
	}
}
