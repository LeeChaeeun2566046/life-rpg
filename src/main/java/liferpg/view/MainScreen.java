package liferpg.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;

import liferpg.controller.MainController;
import liferpg.model.Ability;

public class MainScreen extends JPanel {
	private final JLabel expLabel;
	private final MainController controller;
	private final JProgressBar expBar;
	private final JLabel levelLabel;
	private final JLabel intellLabel = new JLabel();
	private final JLabel physicalLabel = new JLabel();
	private final JLabel cleanLabel = new JLabel();

	public MainScreen(MainController controller, Runnable showList) {
		this.controller = controller;
		setLayout(new BorderLayout());
		setBorder(BorderFactory.createEmptyBorder(30, 30, 30, 80));

		JPanel profilePanel = new JPanel();
		profilePanel.setLayout(new BoxLayout(profilePanel, BoxLayout.Y_AXIS));

		JLabel nameLabel = new JLabel("닉네임: " + controller.getNickname());
		levelLabel = new JLabel();
		expLabel = new JLabel();
		expBar = new JProgressBar();
		refresh();
		expBar.setPreferredSize(new Dimension(250, 18));
		expBar.setMaximumSize(new Dimension(250, 18));

		JPanel abilityPanel = createAbilityPanel();

		nameLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
		levelLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
		expLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
		expBar.setAlignmentX(Component.LEFT_ALIGNMENT);
		abilityPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

		profilePanel.add(nameLabel);
		profilePanel.add(Box.createVerticalStrut(15));

		profilePanel.add(levelLabel);
		profilePanel.add(Box.createVerticalStrut(15));

		profilePanel.add(expLabel);
		profilePanel.add(Box.createVerticalStrut(5));

		profilePanel.add(expBar);
		profilePanel.add(Box.createVerticalStrut(40));

		profilePanel.add(abilityPanel);

		JPanel characterPanel = createCharacterPanel();

		JButton questButton = new JButton("퀘스트/업적 목록보기");

		questButton.addActionListener(e -> showList.run());

		JPanel centerPanel = new JPanel(new GridLayout(1, 2));
		centerPanel.add(profilePanel);
		centerPanel.add(characterPanel);

		add(centerPanel, BorderLayout.CENTER);
		add(questButton, BorderLayout.SOUTH);

	}

	private JPanel createCharacterPanel() {
		JPanel characterPanel = new JPanel();
		characterPanel.add(new JLabel("캐릭터 이미지"));
		return characterPanel;
	}

	public void refresh() {
		int currentExp = controller.getExp();
		int requiredExp = controller.getRequiredExp();
		levelLabel.setText("Lv." + controller.getLevel());
		expLabel.setText("EXP " + currentExp + "/" + requiredExp);
		expBar.setMaximum(requiredExp);
		expBar.setValue(currentExp);
		intellLabel.setText("지능 " + controller.getAbilityPercent(Ability.INTELLIGENCE) + "%");
		physicalLabel.setText("체력 " + controller.getAbilityPercent(Ability.STAMINA) + "%");
		cleanLabel.setText("청결도 " + controller.getAbilityPercent(Ability.CLEANLINESS) + "%");

	}

	private JPanel createAbilityPanel() {
		JPanel abilityPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));

		abilityPanel.setMaximumSize(new Dimension(400, 35));
		abilityPanel.add(intellLabel);
		abilityPanel.add(physicalLabel);
		abilityPanel.add(cleanLabel);
		return abilityPanel;
	}

}
