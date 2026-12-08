package liferpg.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.List;
import java.util.Properties;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import liferpg.connector.DatabaseConnector;
import liferpg.connector.SchemaInitializer;
import liferpg.dao.QuestDao;
import liferpg.dao.QuestsetDao;
import liferpg.dao.UserDao;
import liferpg.model.Ability;
import liferpg.model.Quest;
import liferpg.model.QuestSet;
import liferpg.model.User;

/**
 * QuestService 통합 테스트 (실제 MariaDB 사용)
 * - 교수님 피드백 "껐다 켜도 유지"를 검증: 저장 후 loadOrCreateUser()로 다시 불러와 확인
 * - 접속 정보는 src/main/resources/db/db.properties에서 읽음. DB에 연결할 수 없으면 테스트를 건너뜀
 * - 테스트마다 새 유저를 만들고, 끝나면 삭제 (quest, questset은 외래키 CASCADE로 함께 삭제)
 */
@DisplayName("QuestService 통합 테스트 (MariaDB)")
class QuestServiceTest {

    private static QuestService questService;
    private static UserDao userDao;

    private String nickname;
    private User user;

    @BeforeAll
    static void connectDatabase() throws Exception {
        Properties p = DatabaseConnector.loadDefaults();
        boolean connected = DatabaseConnector.configure(
                p.getProperty("user"), p.getProperty("password"), p.getProperty("url"));
        assumeTrue(connected, "MariaDB에 연결할 수 없어 통합 테스트를 건너뜁니다 (db.properties 확인)");
        SchemaInitializer.initializeIfNeeded();

        DatabaseConnector connector = new DatabaseConnector();
        userDao = new UserDao(connector);
        questService = new QuestService(new QuestDao(connector), new QuestsetDao(connector), userDao, new ExpService());
    }

    @BeforeEach
    void createTestUser() throws Exception {
        nickname = "test-" + System.nanoTime();
        user = questService.loadOrCreateUser(nickname);
    }

    @AfterEach
    void deleteTestUser() throws Exception {
        userDao.deleteUser(user.getUserId());
    }

    // 앱을 껐다 켠 것처럼 같은 닉네임으로 DB에서 다시 불러온다
    private User restart() throws Exception {
        return questService.loadOrCreateUser(nickname);
    }

    @Test
    @DisplayName("새 닉네임이면 Lv.1, EXP 0인 유저가 DB에 생성된다")
    void newUserIsCreated() {
        assertTrue(user.getUserId() > 0);
        assertEquals(1, user.getLevel());
        assertEquals(0, user.getExp());
    }

    @Test
    @DisplayName("같은 닉네임으로 다시 불러오면 같은 유저다")
    void sameNicknameLoadsSameUser() throws Exception {
        assertEquals(user.getUserId(), restart().getUserId());
    }

    @Test
    @DisplayName("추가한 퀘스트는 다시 시작해도 목록에 남는다")
    void addedQuestIsSaved() throws Exception {
        questService.addQuest(user, "영단어 암기", QuestService.STUDY, ExpService.NORMAL);

        List<Quest> quests = questService.getQuests(restart());

        assertEquals(1, quests.size());
        assertEquals("영단어 암기", quests.get(0).getTitle());
        assertFalse(quests.get(0).isCompleted());
    }

    @Test
    @DisplayName("퀘스트를 완료하면 EXP가 오르고, 다시 시작해도 유지된다")
    void completedQuestIsSaved() throws Exception {
        Quest quest = questService.addQuest(user, "줄넘기", QuestService.EXERCISE, ExpService.NORMAL);

        QuestService.CompleteResult result = questService.completeQuest(user, quest);
        User reloaded = restart();

        assertEquals(20, result.gainedExp());
        assertEquals(20, reloaded.getExp());
        assertTrue(questService.getQuests(reloaded).get(0).isCompleted());
    }

    @Test
    @DisplayName("레벨업이 DB에 저장된다 (어려움 3번 = 120 EXP → Lv.2, EXP 20)")
    void levelUpIsSaved() throws Exception {
        for (int i = 0; i < 3; i++) {
            Quest q = questService.addQuest(user, "자바 공부 " + i, QuestService.STUDY, ExpService.HARD);
            questService.completeQuest(user, q);
        }

        User reloaded = restart();

        assertEquals(2, reloaded.getLevel());
        assertEquals(20, reloaded.getExp());
    }

    @Test
    @DisplayName("능력치 비율이 다시 시작해도 유지된다 (공부 3 : 운동 1 → 지능 75%, 체력 25%)")
    void abilityPercentIsRestored() throws Exception {
        for (int i = 0; i < 3; i++) {
            questService.completeQuest(user, questService.addQuest(user, "공부 " + i, QuestService.STUDY, ExpService.EASY));
        }
        questService.completeQuest(user, questService.addQuest(user, "운동", QuestService.EXERCISE, ExpService.EASY));

        User reloaded = restart();

        assertEquals(75, questService.getAbilityPercent(reloaded, Ability.INTELLIGENCE));
        assertEquals(25, questService.getAbilityPercent(reloaded, Ability.STAMINA));
        assertEquals(0, questService.getAbilityPercent(reloaded, Ability.CLEANLINESS));
    }

    @Test
    @DisplayName("이미 완료한 퀘스트는 다시 완료할 수 없다")
    void cannotCompleteTwice() throws Exception {
        Quest quest = questService.addQuest(user, "방 청소", QuestService.SELFCARE, ExpService.EASY);
        questService.completeQuest(user, quest);

        assertThrows(IllegalStateException.class, () -> questService.completeQuest(user, quest));
    }

    @Test
    @DisplayName("업적을 3회로 등록하면 같은 업적에 묶인 퀘스트가 3개 생긴다")
    void questSetCreatesRepeatQuests() throws Exception {
        Quest quest = questService.addQuest(user, "영단어 암기", QuestService.STUDY, ExpService.NORMAL);

        QuestSet set = questService.addQuestSet(user, quest, 3);
        List<Quest> quests = questService.getQuests(user);

        assertEquals(3, quests.size());
        for (Quest q : quests) {
            assertEquals(set.getQuestsetId(), q.getQuestsetId());
        }
        assertNotEquals(quests.get(0).getDueDate(), quests.get(1).getDueDate()); // 마감일이 하루씩 다름
    }

    @Test
    @DisplayName("업적 퀘스트를 모두 완료하면 진행이 3/3이 되고 업적이 달성된다")
    void questSetIsCleared() throws Exception {
        questService.addQuestSet(user, questService.addQuest(user, "영단어 암기", QuestService.STUDY, ExpService.NORMAL), 3);

        boolean cleared = false;
        for (Quest q : questService.getQuests(user)) {
            cleared = questService.completeQuest(user, q).questSetCleared();
        }

        assertTrue(cleared);
        assertEquals(3, questService.getQuestSets(user).get(0).getCompletedNum());
    }

    @Test
    @DisplayName("업적 달성 여부가 다시 시작해도 유지된다")
    void questSetClearedIsSaved() throws Exception {
        questService.addQuestSet(user, questService.addQuest(user, "운동", QuestService.EXERCISE, ExpService.EASY), 2);
        for (Quest q : questService.getQuests(user)) {
            questService.completeQuest(user, q);
        }

        QuestSet saved = questService.getQuestSets(restart()).get(0);

        assertTrue(saved.isCompleted(), "DB의 questset.completed가 저장되지 않았습니다");
    }

    @Test
    @DisplayName("다시 시작하면 유저의 업적 id 목록이 복원된다")
    void questSetIdsAreRestored() throws Exception {
        QuestSet set = questService.addQuestSet(user,
                questService.addQuest(user, "독서", QuestService.STUDY, ExpService.EASY), 2);

        User reloaded = restart();

        assertTrue(reloaded.getQuestsetIdList().contains(set.getQuestsetId()),
                "User.setQuestsetIdList()가 값을 저장하지 않습니다");
    }

    @Test
    @DisplayName("잘못된 입력은 예외로 막는다")
    void invalidInputIsRejected() throws Exception {
        Quest quest = questService.addQuest(user, "정상 퀘스트", QuestService.STUDY, ExpService.EASY);

        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> questService.addQuest(user, "  ", QuestService.STUDY, ExpService.EASY), "빈 이름"),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> questService.addQuest(user, "방 청소", "청소", ExpService.EASY), "없는 카테고리"),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> questService.addQuest(user, "줄넘기", QuestService.EXERCISE, 15), "없는 난이도"),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> questService.addQuestSet(user, quest, 0), "목표 0회"),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> questService.addQuestSet(user, quest, 101), "목표 101회"));
    }
}
