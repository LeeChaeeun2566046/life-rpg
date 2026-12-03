package liferpg.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextField;

import liferpg.controller.ListController;

public class ListScreen extends JPanel {
	private final ListController listController;

	public ListScreen(ListController listController, Runnable showMain) {
		this.listController = listController;

		setLayout(new BorderLayout());
		JPanel centerPanel = new JPanel(new GridLayout(1, 2));

		// 퀘스트 //
		JPanel questPanel = new JPanel();
		questPanel.setLayout(new BorderLayout());
		JLabel questLabel = new JLabel("퀘스트 목록");
		questPanel.add(questLabel, BorderLayout.NORTH);
		
		JPanel questListPanel = new JPanel();
		questListPanel.setLayout(new BoxLayout(questListPanel, BoxLayout.Y_AXIS));
		JScrollPane questScrollPane = new JScrollPane(questListPanel);
		questPanel.add(questScrollPane, BorderLayout.CENTER);

		JButton addQuestButton = new JButton("+퀘스트 추가");
		questPanel.add(addQuestButton, BorderLayout.SOUTH);

		addQuestButton.addActionListener(e -> {
			showQuestDialog(questListPanel);
		});

		// 업적 전체 패널
		JPanel achievementsPanel = new JPanel(new BorderLayout());

		JLabel achievementsLabel = new JLabel("업적 목록");
		achievementsPanel.add(achievementsLabel, BorderLayout.NORTH);

		// 여러 업적을 담을 패널
		JPanel achievementsListPanel = new JPanel();
		achievementsListPanel.setLayout(new BoxLayout(achievementsListPanel, BoxLayout.Y_AXIS));

		JScrollPane achievementsScrollPane = new JScrollPane(achievementsListPanel);

		achievementsPanel.add(achievementsScrollPane, BorderLayout.CENTER);

		JButton addAchievementButton = new JButton("+업적 추가");
		achievementsPanel.add(addAchievementButton, BorderLayout.SOUTH);

		addAchievementButton.addActionListener(e -> {
			showAchievementDialog(achievementsListPanel);
		});

		centerPanel.add(questPanel);
		centerPanel.add(achievementsPanel);
		add(centerPanel, BorderLayout.CENTER);

		JButton backButton = new JButton("메인 화면으로 돌아가기");

		backButton.addActionListener(e -> showMain.run());
		add(backButton, BorderLayout.SOUTH);

	} 

	private void showQuestDialog(JPanel questListPanel) {
		// 퀘스트 추가 입력창을 담는 패널
		JPanel inputPanel = new JPanel(new GridLayout(3, 2, 10, 10));

		// 퀘스트 이름 입력
		JTextField nameField = new JTextField(15);

		// 카테고리 선택
		String[] categories = { "공부", "운동", "자기관리" };
		JComboBox<String> categoryBox = new JComboBox<>(categories);

		// 난이도 선택
		String[] difficulties = { "쉬움", "중간", "어려움" };
		JComboBox<String> difficultyBox = new JComboBox<>(difficulties);

		// 입력창에 구성요소 추가
		inputPanel.add(new JLabel("퀘스트 이름"));
		inputPanel.add(nameField);

		inputPanel.add(new JLabel("카테고리"));
		inputPanel.add(categoryBox);

		inputPanel.add(new JLabel("난이도"));
		inputPanel.add(difficultyBox);

		// 등록 및 취소 버튼이 있는 창 표시
		int result = JOptionPane.showConfirmDialog(this, inputPanel, "퀘스트 추가", JOptionPane.OK_CANCEL_OPTION);

		if (result == JOptionPane.OK_OPTION) {
			String questName = nameField.getText().trim();
			String category = (String) categoryBox.getSelectedItem();
			String difficulty = (String) difficultyBox.getSelectedItem();

			if (questName.isEmpty()) {
				JOptionPane.showMessageDialog(this, "퀘스트 이름을 입력하세요.");
				return;
			}

			addQuestItem(questListPanel, questName, category, difficulty);
		}
	}

	private void addQuestItem(JPanel questListPanel, String questName, String category, String difficulty) {

		int exp = listController.previewExp(difficulty);

		JPanel questItemPanel = new JPanel();
		questItemPanel.setLayout(new BorderLayout(10, 0));

		JPanel informationPanel = new JPanel();
		informationPanel.setLayout(new BoxLayout(informationPanel, BoxLayout.Y_AXIS));

		JLabel questItemName = new JLabel(questName);
		JLabel questItemInformation = new JLabel(category + " / " + difficulty + " / +" + exp + "EXP");

		JCheckBox questItemCheck = new JCheckBox();
		questItemCheck.addActionListener(e -> {
			if (questItemCheck.isSelected()) {
				listController.completeQuest(category, difficulty);
				// 같은 화면에서 완료한 퀘스트를 다시 눌러 보상을 받는 것을 막는다.
				questItemCheck.setEnabled(false);
			}
		});

		informationPanel.add(questItemName);
		informationPanel.add(questItemInformation);

		questItemPanel.add(informationPanel, BorderLayout.WEST);
		questItemPanel.add(questItemCheck, BorderLayout.EAST);

		questItemPanel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Color.GRAY),
				BorderFactory.createEmptyBorder(10, 15, 10, 15)));

		questItemPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 85));

		questListPanel.add(questItemPanel);
		questListPanel.add(Box.createVerticalStrut(15));

		questListPanel.revalidate();
		questListPanel.repaint();
	}

	private void addAchievementItem(JPanel achievementsListPanel, String name, int goal, int current) {

		// 업적 하나의 패널
		JPanel achievementItemPanel = new JPanel(new BorderLayout(10, 0));

		JLabel achievementName = new JLabel(name);

		// 진행 상황 표시 영역
		JPanel progressPanel = new JPanel();
		progressPanel.setLayout(new BoxLayout(progressPanel, BoxLayout.Y_AXIS));

		JLabel progressLabel = new JLabel("목표 " + goal + "회 / 현재 " + current + "회");

		JProgressBar progressBar = new JProgressBar(0, goal);
		progressBar.setValue(current);

		progressPanel.add(progressLabel);
		progressPanel.add(progressBar);

		achievementItemPanel.add(achievementName, BorderLayout.WEST);
		achievementItemPanel.add(progressPanel, BorderLayout.CENTER);

		achievementItemPanel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Color.GRAY),
				BorderFactory.createEmptyBorder(10, 15, 10, 15)));

		achievementItemPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));

		achievementsListPanel.add(achievementItemPanel);
		achievementsListPanel.add(Box.createVerticalStrut(15));

		achievementsListPanel.revalidate();
		achievementsListPanel.repaint();
	}

	private void showAchievementDialog(JPanel achievementsListPanel) {
		String[] options = { "새로 등록", "기존 퀘스트 선택" };

		int choice = JOptionPane.showOptionDialog(this, "업적을 어떻게 등록할까요?", "업적 등록", JOptionPane.DEFAULT_OPTION,
				JOptionPane.QUESTION_MESSAGE, null, options, options[0]);

		if (choice == JOptionPane.CLOSED_OPTION) {
			return;
		}

		if (choice == 1) {
			JOptionPane.showMessageDialog(this, "기존 퀘스트 선택 기능은 준비 중입니다.");
			return;
		}
		// 업적 추가 입력창
		JPanel inputPanel = new JPanel(new GridLayout(4, 2, 10, 10));

		// 업적 이름
		JTextField nameField = new JTextField(15);

		// 목표 횟수
		JTextField goalField = new JTextField(10);

		inputPanel.add(new JLabel("업적 이름"));
		inputPanel.add(nameField);

		String[] categories = { "공부", "운동", "자기관리" };
		JComboBox<String> categoryBox = new JComboBox<>(categories);
		inputPanel.add(new JLabel("카테고리"));
		inputPanel.add(categoryBox);

		String[] difficulties = { "쉬움", "중간", "어려움" };
		JComboBox<String> difficultyBox = new JComboBox<>(difficulties);
		inputPanel.add(new JLabel("난이도"));
		inputPanel.add(difficultyBox);

		inputPanel.add(new JLabel("목표 횟수"));
		inputPanel.add(goalField);

		// 등록 및 취소 버튼
		int result = JOptionPane.showConfirmDialog(this, inputPanel, "업적 추가", JOptionPane.OK_CANCEL_OPTION);

		if (result == JOptionPane.OK_OPTION) {

			String name = nameField.getText().trim();
			String goalText = goalField.getText().trim();

			// 이름을 입력하지 않았을 때
			if (name.isEmpty()) {
				JOptionPane.showMessageDialog(this, "업적 이름을 입력하세요.");
				return;
			}

			// 목표 횟수를 숫자로 변환
			try {
				int goal = Integer.parseInt(goalText);

				if (goal <= 0) {
					JOptionPane.showMessageDialog(this, "목표 횟수는 1 이상이어야 합니다.");
					return;
				}
				String category = (String) categoryBox.getSelectedItem();
				String difficulty = (String) difficultyBox.getSelectedItem();

				addAchievementItem(achievementsListPanel, name, goal, 0);

			} catch (NumberFormatException ex) {
				JOptionPane.showMessageDialog(this, "목표 횟수는 숫자로 입력하세요.");
			}
		}

	}

}
