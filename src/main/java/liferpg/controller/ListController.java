package liferpg.controller;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

import liferpg.model.Ability;
import liferpg.model.Quest;
import liferpg.model.QuestSet;
import liferpg.model.User;
import liferpg.service.ExpService;
import liferpg.service.QuestService;
import liferpg.service.QuestService.CompleteResult;

/**
 * 퀘스트/업적 화면(ListScreen)의 요청을 받아 QuestService에 전달하는 컨트롤러.
 * - 화면에서 받은 글자("쉬움" 등)를 Service가 쓰는 값으로 바꿔 준다.
 * - Service의 IOException(DB 오류)을 UncheckedIOException으로 바꿔서,
 *   화면에서는 try-catch(RuntimeException) 하나로 오류 메시지를 띄울 수 있게 한다.
 */
public class ListController {

    private final User user;
    private final ExpService expService;
    private final QuestService questService;

    public ListController(User user, ExpService expService, QuestService questService) {
        this.user = user;
        this.expService = expService;
        this.questService = questService;
    }

    // ===== 조회 =====

    // 카테고리 선택 목록 (공부, 운동, 자기관리)
    public List<String> getCategories() {
        return questService.getCategories();
    }

    // 저장된 퀘스트 전체 (앱을 다시 켰을 때 목록 그리기용)
    public List<Quest> getQuests() {
        try {
            return questService.getQuests(user);
        } catch (IOException e) {
            throw new UncheckedIOException("퀘스트 목록을 불러오지 못했습니다.", e);
        }
    }

    // 업적으로 등록할 수 있는 퀘스트 (미완료 + 아직 업적에 안 묶인 것)
    public List<Quest> getRegistrableQuests() {
        try {
            return questService.getRegistrableQuests(user);
        } catch (IOException e) {
            throw new UncheckedIOException("등록 가능한 퀘스트를 불러오지 못했습니다.", e);
        }
    }

    // 업적 목록 (진행 표시: getCompletedNum() / getRepeatNum())
    public List<QuestSet> getQuestSets() {
        try {
            return questService.getQuestSets(user);
        } catch (IOException e) {
            throw new UncheckedIOException("업적 목록을 불러오지 못했습니다.", e);
        }
    }

    // 난이도 글자에 맞는 경험치 미리보기 (예: "보통" -> 20)
    public int previewExp(String difficultyText) {
        return expService.getExpByDifficulty(toDifficulty(difficultyText));
    }

    // 난이도 숫자를 화면용 글자로 (예: 20 -> "보통")
    public String toDifficultyText(int difficulty) {
        if (difficulty == ExpService.EASY) return "쉬움";
        if (difficulty == ExpService.NORMAL) return "보통";
        if (difficulty == ExpService.HARD) return "어려움";
        return String.valueOf(difficulty);
    }

    // ===== 추가 / 완료 =====

    // 퀘스트 추가 (DB 저장 후 저장된 Quest를 돌려줌)
    public Quest addQuest(String title, String category, String difficultyText) {
        try {
            return questService.addQuest(user, title, category, toDifficulty(difficultyText));
        } catch (IOException e) {
            throw new UncheckedIOException("퀘스트를 저장하지 못했습니다.", e);
        }
    }

    // 퀘스트 완료 (경험치, 레벨, 능력치, 업적 횟수까지 Service가 한 번에 처리)
    public CompleteResult completeQuest(Quest quest) {
        try {
            return questService.completeQuest(user, quest);
        } catch (IOException e) {
            throw new UncheckedIOException("퀘스트 완료를 저장하지 못했습니다.", e);
        }
    }

    // 선택한 퀘스트를 업적으로 등록
    public QuestSet addQuestSet(Quest quest, int repeatNum) {
        try {
            return questService.addQuestSet(user, quest, repeatNum);
        } catch (IOException e) {
            throw new UncheckedIOException("업적을 저장하지 못했습니다.", e);
        }
    }

    // ===== 이전 방식 (화면이 Quest 객체 방식으로 바뀌면 삭제) =====

    /**
     * @deprecated DB에 저장되지 않는 이전 방식입니다. completeQuest(Quest)를 사용하세요.
     * 현재 ListScreen이 아직 이 메서드를 호출하고 있어서, 화면 수정 전까지만 남겨 둡니다.
     */
    @Deprecated
    public boolean completeQuest(String categoryText, String difficultyText) {
        int gained = expService.getExpByDifficulty(toDifficulty(difficultyText));
        boolean leveledUp = expService.addExp(user, gained);

        String ability = toAbility(categoryText);
        if (ability != null) {
            user.getAbilityPoints().merge(ability, 1, Integer::sum);
        }
        user.setCompletedCount(user.getCompletedCount() + 1);
        return leveledUp;
    }

    // ===== 변환 =====

    private int toDifficulty(String text) {
        switch (text) {
            case "쉬움":   return ExpService.EASY;
            case "보통":
            case "중간":   return ExpService.NORMAL;
            case "어려움": return ExpService.HARD;
            default: throw new IllegalArgumentException("알 수 없는 난이도: " + text);
        }
    }

    // 이전 방식 전용 (삭제 예정)
    private String toAbility(String category) {
        switch (category) {
            case "공부":     return Ability.INTELLIGENCE;
            case "운동":     return Ability.STAMINA;
            case "자기관리": return Ability.CLEANLINESS;
            default: return null;
        }
    }
}
