package liferpg.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.List;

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
import liferpg.model.Quest;
import liferpg.model.QuestSet;

public class ListScreen extends JPanel {
	private final ListController listController;
	private final JPanel achievementsListPanel = new JPanel();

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

		refreshQuests(questListPanel);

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
		achievementsListPanel.setLayout(new BoxLayout(achievementsListPanel, BoxLayout.Y_AXIS));

		JScrollPane achievementsScrollPane = new JScrollPane(achievementsListPanel);

		achievementsPanel.add(achievementsScrollPane, BorderLayout.CENTER);
		refreshAchievements(achievementsListPanel);

		JButton addAchievementButton = new JButton("+업적 추가");
		achievementsPanel.add(addAchievementButton, BorderLayout.SOUTH);

		addAchievementButton.addActionListener(e -> {
			showAchievementDialog(achievementsListPanel, questListPanel);
		});

		centerPanel.add(questPanel);
		centerPanel.add(achievementsPanel);
		add(centerPanel, BorderLayout.CENTER);

		JButton backButton = new JButton("메인 화면으로 돌아가기");

		backButton.addActionListener(e -> showMain.run());
		add(backButton, BorderLayout.SOUTH);

	}

	private void refreshAchievements(JPanel achievementsListPanel) {
		try {
			List<QuestSet> questSets = listController.getQuestSets();
			List<Quest> quests = listController.getQuests();

			achievementsListPanel.removeAll();

			for (QuestSet questSet : questSets) {
				String title = "업적 " + questSet.getQuestsetId();

				for (Quest quest : quests) {
					Integer linkedId = quest.getQuestsetId();
					if (linkedId != null && linkedId == questSet.getQuestsetId()) {
						title = quest.getTitle();
						break;
					}
				}

				addAchievementItem(achievementsListPanel, title, questSet.getRepeatNum(), questSet.getCompletedNum());
			}

			achievementsListPanel.revalidate();
			achievementsListPanel.repaint();
		} catch (java.io.UncheckedIOException e) {
			JOptionPane.showMessageDialog(this, e.getMessage());
		}
	}

	private void refreshQuests(JPanel questListPanel) {
		try {
			List<Quest> quests = listController.getQuests();
			questListPanel.removeAll();

			for (Quest quest : quests) {
				addQuestItem(questListPanel, quest);
			}

			questListPanel.revalidate();
			questListPanel.repaint();
		} catch (java.io.UncheckedIOException e) {
			JOptionPane.showMessageDialog(this, e.getMessage());
		}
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
		String[] difficulties = { "쉬움", "보통", "어려움" };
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
			try {
				Quest quest = listController.addQuest(questName, category, difficulty);
				addQuestItem(questListPanel, quest);
			} catch (java.io.UncheckedIOException e) {
				JOptionPane.showMessageDialog(this, e.getMessage());
			}
		}
	}

	private void addQuestItem(JPanel questListPanel, Quest quest) {
		String questName = quest.getTitle();
		String category = quest.getCategory();
		String difficulty = listController.toDifficultyText(quest.getDifficulty());
		int exp = listController.previewExp(difficulty);

		JPanel questItemPanel = new JPanel();
		questItemPanel.setLayout(new BorderLayout(10, 0));

		JPanel informationPanel = new JPanel();
		informationPanel.setLayout(new BoxLayout(informationPanel, BoxLayout.Y_AXIS));

		JLabel questItemName = new JLabel(questName);
		JLabel questItemInformation = new JLabel(category + " / " + difficulty + " / +" + exp + "EXP");

		JCheckBox questItemCheck = new JCheckBox();
		questItemCheck.setSelected(quest.isCompleted());
		questItemCheck.setEnabled(!quest.isCompleted());
		questItemCheck.addActionListener(e -> {
			if (questItemCheck.isSelected()) {
				try {
					listController.completeQuest(quest);
					questItemCheck.setEnabled(false);
					refreshAchievements(achievementsListPanel);
				} catch (java.io.UncheckedIOException ex) {
					questItemCheck.setSelected(false);
					JOptionPane.showMessageDialog(this, ex.getMessage());
				}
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

	private void showAchievementDialog(JPanel achievementsListPanel, JPanel questListPanel) {
		List<Quest> quests;
		try {
			quests = listController.getRegistrableQuests();
		} catch (java.io.UncheckedIOException e) {
			JOptionPane.showMessageDialog(this, e.getMessage());
			return;
		}

		if (quests.isEmpty()) {
			JOptionPane.showMessageDialog(this, "업적으로 등록할 수 있는 퀘스트가 없습니다.");
			return;
		}

		JComboBox<String> questBox = new JComboBox<>();
		for (Quest quest : quests) {
			questBox.addItem(quest.getTitle());
		}

		JTextField goalField = new JTextField("3");
		JPanel inputPanel = new JPanel(new GridLayout(2, 2, 10, 10));
		inputPanel.add(new JLabel("퀘스트"));
		inputPanel.add(questBox);
		inputPanel.add(new JLabel("목표 횟수"));
		inputPanel.add(goalField);

		int result = JOptionPane.showConfirmDialog(this, inputPanel, "업적 등록", JOptionPane.OK_CANCEL_OPTION);
		if (result != JOptionPane.OK_OPTION) {
			return;
		}

		int goal;
		try {
			goal = Integer.parseInt(goalField.getText().trim());
		} catch (NumberFormatException e) {
			JOptionPane.showMessageDialog(this, "목표 횟수는 숫자로 입력하세요.");
			return;
		}

		if (goal < 1) {
			JOptionPane.showMessageDialog(this, "목표 횟수는 1 이상이어야 합니다.");
			return;
		}

		Quest selectedQuest = quests.get(questBox.getSelectedIndex());
		try {
			QuestSet questSet = listController.addQuestSet(selectedQuest, goal);
			addAchievementItem(achievementsListPanel, selectedQuest.getTitle(), questSet.getRepeatNum(),
					questSet.getCompletedNum());
			refreshQuests(questListPanel);
		} catch (java.io.UncheckedIOException e) {
			JOptionPane.showMessageDialog(this, e.getMessage());
		}
	}

}
