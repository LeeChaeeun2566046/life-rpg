package liferpg.service;

import java.io.IOException;
import java.util.Map;

import liferpg.dao.QuestDao;
import liferpg.dao.QuestsetDao;
import liferpg.dao.UserDao;
import liferpg.model.Ability;
import liferpg.model.Quest;
import liferpg.model.QuestSet;
import liferpg.model.User;

public class QuestService {

    // 카테고리 상수
    public static final String STUDY = "공부";
    public static final String EXERCISE = "운동";
    public static final String SELFCARE = "자기관리";

    // 카테고리 -> 능력치 매핑
    private static final Map<String, String> CATEGORY_TO_ABILITY = Map.of(
            STUDY, Ability.INTELLIGENCE,
            EXERCISE, Ability.STAMINA,
            SELFCARE, Ability.CLEANLINESS
    );

    // view가 알림을 띄울 때 쓰는 정보
    public record CompleteResult(int gainedExp, boolean leveledUp, int level, boolean questSetCleared) {}

    private final QuestDao questDao;
    private final QuestsetDao questsetDao;
    private final UserDao userDao;
    private final ExpService expService;

    public QuestService(QuestDao questDao, QuestsetDao questsetDao,
                        UserDao userDao, ExpService expService) {
        this.questDao = questDao;
        this.questsetDao = questsetDao;
        this.userDao = userDao;
        this.expService = expService;
    }

    // 퀘스트 완료 처리 (user는 view/controller가 들고 있는 로그인 유저)
    public CompleteResult completeQuest(User user, Quest quest) throws IOException {

        // 바꾸기 전 검증
        validate(user, quest);

        // 메모리 상의 User / Quest 갱신
        int gainedExp = expService.getExpByDifficulty(quest.getDifficulty());
        boolean leveledUp = expService.addExp(user, gainedExp);
        user.setCompletedCount(user.getCompletedCount() + 1);

        String ability = CATEGORY_TO_ABILITY.get(quest.getCategory());
        if (ability != null) {
            user.getAbilityPoints().merge(ability, 1, Integer::sum);
        }
        quest.setCompleted(true);

        // DB 저장
        saveToDb(user, quest, leveledUp);

        // Questset 처리
        boolean questSetCleared = updateQuestSet(quest);

        // 결과 반환
        return new CompleteResult(gainedExp, leveledUp, user.getLevel(), questSetCleared);
    }

    private void validate(User user, Quest quest) {
        if (user == null || quest == null) {
            throw new IllegalArgumentException("user와 quest는 null일 수 없습니다.");
        }
        if (quest.isCompleted()) {
            throw new IllegalStateException("이미 완료된 퀘스트입니다.");
        }
        if (quest.getUserId() != user.getUserId()) {
            throw new IllegalArgumentException("다른 사용자의 퀘스트입니다.");
        }
    }

    private void saveToDb(User user, Quest quest, boolean leveledUp) throws IOException {
        questDao.questComplete(quest.getQuestId());
        userDao.updateExp(user.getUserId(), user.getExp());
        if (leveledUp) {
            userDao.updateLevel(user.getUserId(), user.getLevel());
        }
        // UserDao에 메서드가 생길시 저장 (현재는 메모리의 User에만 반영)
        //  - completedCount 저장
        //  - abilityPoints 저장
    }

    // 세트에 속한 퀘스트면 completedNum을 올리고, repeatNum에 처음 도달했을 때만 true
    private boolean updateQuestSet(Quest quest) throws IOException {
        Integer questsetId = quest.getQuestsetId();
        if (questsetId == null || questsetId <= 0) {   // 일회성 퀘스트
            return false;
        }

        QuestSet questSet = questsetDao.findById(questsetId);
        if (questSet.getQuestsetId() == 0) {            // DAO가 못 찾을시 빈 객체를 돌려줌
            return false;
        }

        int newCompletedNum = questSet.getCompletedNum() + 1;
        questSet.setCompletedNum(newCompletedNum);
        questsetDao.updateCompletedNum(questsetId, newCompletedNum);

        boolean cleared = (newCompletedNum == questSet.getRepeatNum());
        if (cleared) {
            // 세트 클리어 보상
        }
        return cleared;
    }
}