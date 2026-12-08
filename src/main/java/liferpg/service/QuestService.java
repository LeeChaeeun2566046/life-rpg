package liferpg.service;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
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

    // DB 컬럼 길이 (schema.sql 기준)
    private static final int MAX_TITLE_LENGTH = 50;
    private static final int MAX_NICKNAME_LENGTH = 50;
    
    // 업적 목표 횟수 상한 (등록할 때 퀘스트를 그만큼 생성하므로 제한)
    private static final int MAX_REPEAT_NUM = 100;

    // 카테고리 -> 능력치 매핑 (카테고리를 늘릴 때는 여기에 한 줄 추가)
    private static final Map<String, String> CATEGORY_TO_ABILITY;
    static {
        Map<String, String> map = new LinkedHashMap<>();   // 화면에 보여줄 순서 유지
        map.put(STUDY, Ability.INTELLIGENCE);
        map.put(EXERCISE, Ability.STAMINA);
        map.put(SELFCARE, Ability.CLEANLINESS);
        CATEGORY_TO_ABILITY = Collections.unmodifiableMap(map);
    }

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

    // 화면의 카테고리 선택 목록
    public List<String> getCategories() {
        return new ArrayList<>(CATEGORY_TO_ABILITY.keySet());
    }

    // 닉네임으로 유저를 불러오고, 없으면 새로 생성 (시작 시 호출)
    public User loadOrCreateUser(String nickname) throws IOException {
        if (nickname == null || nickname.trim().isEmpty()) {
            throw new IllegalArgumentException("닉네임을 입력하세요.");
        }
        String name = nickname.trim();
        if (name.length() > MAX_NICKNAME_LENGTH) {
            throw new IllegalArgumentException("닉네임은 " + MAX_NICKNAME_LENGTH + "자 이하여야 합니다.");
        }

        User user = findUserByNickname(name);
        if (user == null) {
            user = createUser(name);
        }

        List<Quest> quests = fetchQuests(user.getUserId());
        List<Integer> questIds = new ArrayList<>();
        for (Quest quest : quests) {
            questIds.add(quest.getQuestId());
        }
        user.setQuestIdList(questIds);
        user.setQuestsetIdList(fetchQuestSetIds(user.getUserId()));
        restoreProgress(user, quests);
        return user;
    }

    // 유저의 퀘스트 목록 (항상 DB에서 읽어서 화면을 다시 만들어도 유지)
    public List<Quest> getQuests(User user) throws IOException {
        return fetchQuests(user.getUserId());
    }

    // 업적으로 등록할 수 있는 퀘스트 목록 (미완료 + 아직 업적에 속하지 않은 퀘스트)
    public List<Quest> getRegistrableQuests(User user) throws IOException {
        List<Quest> result = new ArrayList<>();
        for (Quest quest : fetchQuests(user.getUserId())) {
            if (!quest.isCompleted() && !hasQuestSet(quest)) {
                result.add(quest);
            }
        }
        return result;
    }

    // 유저의 업적(퀘스트 세트) 목록 - 진행 표시용 (completedNum / repeatNum)
    public List<QuestSet> getQuestSets(User user) throws IOException {
        return fetchQuestSets(user.getUserId());
    }

    // 퀘스트 추가 (마감일은 오늘)
    public Quest addQuest(User user, String title, String category, int difficulty) throws IOException {
        return addQuest(user, title, category, difficulty, LocalDate.now());
    }

    public Quest addQuest(User user, String title, String category, int difficulty,
                          LocalDate dueDate) throws IOException {
        // 저장 전 검증
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("퀘스트 이름을 입력하세요.");
        }
        String trimmedTitle = title.trim();
        if (trimmedTitle.length() > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException("퀘스트 이름은 " + MAX_TITLE_LENGTH + "자 이하여야 합니다.");
        }
        if (!CATEGORY_TO_ABILITY.containsKey(category)) {
            throw new IllegalArgumentException("허용되지 않은 카테고리: " + category);
        }
        if (!expService.isValidDifficulty(difficulty)) {
            throw new IllegalArgumentException("허용되지 않은 난이도: " + difficulty);
        }

        Quest quest = new Quest();
        quest.setUserId(user.getUserId());
        quest.setTitle(trimmedTitle);
        quest.setCategory(category);
        quest.setDifficulty(difficulty);
        quest.setCompleted(false);
        quest.setDueDate(dueDate != null ? dueDate : LocalDate.now());
        quest.setQuestsetId(null);   // 일회성 퀘스트

        saveNewQuest(quest);
        user.getQuestIdList().add(quest.getQuestId());
        return quest;
    }

    // 선택한 기존 퀘스트를 업적(퀘스트 세트)으로 등록
    // 목표 횟수만큼 같은 퀘스트를 마감일 하루씩 뒤로 미뤄서 만들고, 한 업적으로 묶음
    public QuestSet addQuestSet(User user, Quest quest, int repeatNum) throws IOException {
        // 저장 전 검증
        if (user == null || quest == null) {
            throw new IllegalArgumentException("user와 quest는 null일 수 없습니다.");
        }
        if (quest.getUserId() != user.getUserId()) {
            throw new IllegalArgumentException("다른 사용자의 퀘스트입니다.");
        }
        if (quest.isCompleted()) {
            throw new IllegalStateException("이미 완료된 퀘스트는 업적으로 등록할 수 없습니다.");
        }
        if (hasQuestSet(quest)) {
            throw new IllegalStateException("이미 업적에 등록된 퀘스트입니다.");
        }
        if (repeatNum < 1 || repeatNum > MAX_REPEAT_NUM) {
            throw new IllegalArgumentException("목표 횟수는 1 이상 " + MAX_REPEAT_NUM + " 이하여야 합니다.");
        }

        QuestSet questSet = new QuestSet();
        questSet.setUserId(user.getUserId());
        questSet.setRepeatNum(repeatNum);
        questSet.setCompletedNum(0);
        questSet.setStartDate(LocalDate.now());
        questSet.setConsistent(true);   // schema 기본값
        questSet.setCompleted(false);

        saveNewQuestSet(questSet);

        // 반복 퀘스트 생성 + 선택한 퀘스트 연결 (중간에 실패하면 전부 되돌림)
        List<Quest> repeatQuests = new ArrayList<>();
        try {
            createRepeatQuests(quest, questSet, repeatNum - 1, repeatQuests);
            linkQuestToQuestSet(quest, questSet);
        } catch (IOException | RuntimeException e) {
            rollbackQuestSet(questSet, repeatQuests);
            throw e;
        }

        // 메모리 상의 객체 갱신
        quest.setQuestsetId(questSet.getQuestsetId());
        user.getQuestsetIdList().add(questSet.getQuestsetId());
        for (Quest repeatQuest : repeatQuests) {
            user.getQuestIdList().add(repeatQuest.getQuestId());
        }
        return questSet;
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
        saveToDb(user, quest, ability, leveledUp);

        // Questset 처리
        boolean questSetCleared = updateQuestSet(quest);

        // 결과 반환
        return new CompleteResult(gainedExp, leveledUp, user.getLevel(), questSetCleared);
    }

    // 능력치 비율(%) - 메인 화면의 "지능 N%" 등에 사용 (반올림이라 합이 100이 아닐 수 있음)
    public int getAbilityPercent(User user, String ability) {
        int total = 0;
        for (int points : user.getAbilityPoints().values()) {
            total += points;
        }
        if (total == 0) {
            return 0;
        }
        int points = user.getAbilityPoints().getOrDefault(ability, 0);
        return Math.round(points * 100f / total);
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

    // 업적에 속한 퀘스트인지 (DAO가 NULL을 0으로 읽는 경우 포함)
    private boolean hasQuestSet(Quest quest) {
        return quest.getQuestsetId() != null && quest.getQuestsetId() > 0;
    }

    private void saveToDb(User user, Quest quest, String ability, boolean leveledUp) throws IOException {
        saveQuestCompleted(quest);
        saveExpAndLevel(user, leveledUp);
        saveCompletedCount(user);
        if (ability != null) {
            saveAbilityPoint(user, ability);
        }
    }

    // 완료 횟수/능력치를 저장하는 DAO가 생기기 전까지, 시작 시 완료된 퀘스트를 세어서 복원
    // (UserDao에 저장·조회가 생길시 DB에서 읽어오는 방식으로 교체)
    private void restoreProgress(User user, List<Quest> quests) {
        int completedCount = 0;
        Map<String, Integer> points = new HashMap<>();
        for (Quest quest : quests) {
            if (!quest.isCompleted()) {
                continue;
            }
            completedCount++;
            String ability = CATEGORY_TO_ABILITY.get(quest.getCategory());
            if (ability != null) {
                points.merge(ability, 1, Integer::sum);
            }
        }
        user.setCompletedCount(completedCount);
        user.setAbilityPoints(points);
    }

    // 세트에 속한 퀘스트면 completedNum을 올리고, repeatNum에 처음 도달했을 때만 true
    private boolean updateQuestSet(Quest quest) throws IOException {
        if (!hasQuestSet(quest)) {   // 일회성 퀘스트
            return false;
        }
        int questsetId = quest.getQuestsetId();

        QuestSet questSet = findQuestSet(questsetId);
        if (questSet == null) {
            return false;
        }
        // 이미 클리어된 세트는 다시 세지 않음
        if (questSet.isCompleted() || questSet.getCompletedNum() >= questSet.getRepeatNum()) {
            return false;
        }

        int newCompletedNum = questSet.getCompletedNum() + 1;
        questSet.setCompletedNum(newCompletedNum);
        saveQuestSetProgress(questsetId, newCompletedNum);

        boolean cleared = (newCompletedNum >= questSet.getRepeatNum());
        if (cleared) {
            questSet.setCompleted(true);
            markQuestSetCleared(questsetId);
            // 세트 클리어 보상
        }
        return cleared;
    }

    // DAO 접근 (DAO가 바뀌면 이 아래 메서드만 수정)

    // 닉네임으로 조회 (DAO에 findByNickname이 생길시 교체)
    private User findUserByNickname(String nickname) throws IOException {
        for (User user : userDao.findAll()) {
            if (nickname.equals(user.getNickname())) {
                return user;
            }
        }
        return null;
    }

    private User createUser(String nickname) throws IOException {
        User user = new User();
        user.setNickname(nickname);
        userDao.insertUser(user);
        if (user.getUserId() <= 0) {   // DAO가 예외를 삼키므로 직접 확인
            throw new IllegalStateException("유저를 생성하지 못했습니다: " + nickname);
        }
        return user;
    }

    // 유저의 퀘스트 전체 조회 (전용 조회 메서드가 DAO에 생길시 교체)
    private List<Quest> fetchQuests(int userId) throws IOException {
        List<Quest> quests = new ArrayList<>();
        for (int questId : questDao.findAllByUserId(userId)) {
            quests.add(questDao.findByQuestId(questId));
        }
        return quests;
    }

    private List<Integer> fetchQuestSetIds(int userId) throws IOException {
        return questsetDao.findAllByUserId(userId);
    }

    // 유저의 업적 전체 조회
    private List<QuestSet> fetchQuestSets(int userId) throws IOException {
        List<QuestSet> questSets = new ArrayList<>();
        for (int questsetId : fetchQuestSetIds(userId)) {
            QuestSet questSet = findQuestSet(questsetId);
            if (questSet != null) {
                questSets.add(questSet);
            }
        }
        return questSets;
    }

    private void saveNewQuest(Quest quest) throws IOException {
        questDao.insertQuest(quest);
        if (quest.getQuestId() <= 0) {   // DAO가 예외를 삼키므로 직접 확인
            throw new IllegalStateException("퀘스트를 저장하지 못했습니다: " + quest.getTitle());
        }
    }

    private void saveNewQuestSet(QuestSet questSet) throws IOException {
        questsetDao.insertQuestset(questSet);
        if (questSet.getQuestsetId() <= 0) {   // DAO가 예외를 삼키므로 직접 확인
            throw new IllegalStateException("업적을 저장하지 못했습니다.");
        }
    }

    // 퀘스트를 업적에 연결
    private void linkQuestToQuestSet(Quest quest, QuestSet questSet) throws IOException {
        questDao.updateQuestsetId(quest.getQuestId(), questSet.getQuestsetId());
        if (questDao.findQuestsetId(quest.getQuestId()) != questSet.getQuestsetId()) {
            throw new IllegalStateException("퀘스트를 업적에 연결하지 못했습니다: " + quest.getTitle());
        }
    }

    private void saveQuestCompleted(Quest quest) throws IOException {
        questDao.questComplete(quest.getQuestId());
    }

    private void saveExpAndLevel(User user, boolean leveledUp) throws IOException {
        userDao.updateExp(user.getUserId(), user.getExp());
        if (leveledUp) {
            userDao.updateLevel(user.getUserId(), user.getLevel());
        }
    }
    
    // 같은 퀘스트를 마감일 하루씩 뒤로 미뤄서 count개 만들어 업적에 묶음
    private void createRepeatQuests(Quest base, QuestSet questSet, int count,
                                    List<Quest> created) throws IOException {
        LocalDate startDate = base.getDueDate() != null ? base.getDueDate() : LocalDate.now();
        for (int i = 1; i <= count; i++) {
            Quest copy = new Quest();
            copy.setUserId(base.getUserId());
            copy.setTitle(base.getTitle());
            copy.setCategory(base.getCategory());
            copy.setDifficulty(base.getDifficulty());
            copy.setCompleted(false);
            copy.setDueDate(startDate.plusDays(i));
            copy.setQuestsetId(questSet.getQuestsetId());
            saveNewQuest(copy);
            created.add(copy);
        }
    }

    // 업적 등록에 실패했을 때 만들어 둔 반복 퀘스트와 업적을 지움
    private void rollbackQuestSet(QuestSet questSet, List<Quest> repeatQuests) throws IOException {
        for (Quest repeatQuest : repeatQuests) {
            questDao.deleteQuest(repeatQuest.getQuestId());
        }
        questsetDao.deleteQuestset(questSet.getQuestsetId());
    }

    private void saveCompletedCount(User user) throws IOException {
        // UserDao에 completed_count 갱신 메서드가 생길시 호출
    }

    private void saveAbilityPoint(User user, String ability) throws IOException {
        // 능력치 저장 위치(컬럼/테이블)가 정해질시 호출
    }

    private QuestSet findQuestSet(int questsetId) throws IOException {
        QuestSet questSet = questsetDao.findById(questsetId);
        // DAO가 못 찾을시 빈 객체를 돌려주므로 id로 판단
        return questSet.getQuestsetId() == 0 ? null : questSet;
    }

    private void saveQuestSetProgress(int questsetId, int completedNum) throws IOException {
        questsetDao.updateCompletedNum(questsetId, completedNum);
    }

    private void markQuestSetCleared(int questsetId) throws IOException {
        questsetDao.updateCompleted(questsetId, true);
    }
}