package liferpg.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import liferpg.model.User;

/**
 * ExpService 단위 테스트 (DB 없이 실행)
 * - 난이도별 EXP, 필요 EXP, 레벨업 경계값, 남은 EXP 이월, 만렙 처리
 */
@DisplayName("ExpService 단위 테스트")
class ExpServiceTest {

    private ExpService expService;

    @BeforeEach
    void setUp() {
        expService = new ExpService();
    }

    // 테스트용 유저 (레벨, EXP 지정)
    private User userWith(int level, int exp) {
        User user = new User();
        user.setLevel(level);
        user.setExp(exp);
        return user;
    }

    @Test
    @DisplayName("난이도별 EXP: 쉬움 10, 보통 20, 어려움 40")
    void expByDifficulty() {
        assertEquals(10, expService.getExpByDifficulty(ExpService.EASY));
        assertEquals(20, expService.getExpByDifficulty(ExpService.NORMAL));
        assertEquals(40, expService.getExpByDifficulty(ExpService.HARD));
    }

    @Test
    @DisplayName("허용되지 않은 난이도는 예외로 막는다")
    void invalidDifficultyThrows() {
        assertFalse(expService.isValidDifficulty(15));
        assertThrows(IllegalArgumentException.class, () -> expService.getExpByDifficulty(15));
        assertThrows(IllegalArgumentException.class, () -> expService.getExpByDifficulty(0));
    }

    @Test
    @DisplayName("다음 레벨까지 필요한 EXP는 레벨 x 100")
    void requiredExp() {
        assertEquals(100, expService.getRequiredExp(1));
        assertEquals(500, expService.getRequiredExp(5));
    }

    @Test
    @DisplayName("경계값: 필요 EXP보다 1 적으면 레벨업하지 않는다 (99/100)")
    void noLevelUpBelowRequired() {
        User user = userWith(1, 89);

        boolean leveledUp = expService.addExp(user, 10);

        assertFalse(leveledUp);
        assertEquals(1, user.getLevel());
        assertEquals(99, user.getExp());
    }

    @Test
    @DisplayName("경계값: 정확히 필요 EXP가 되면 레벨업하고 EXP는 0")
    void levelUpExactlyAtRequired() {
        User user = userWith(1, 80);

        boolean leveledUp = expService.addExp(user, 20);

        assertTrue(leveledUp);
        assertEquals(2, user.getLevel());
        assertEquals(0, user.getExp());
    }

    @Test
    @DisplayName("레벨업하고 남은 EXP는 다음 레벨로 이월된다")
    void leftoverExpCarriesOver() {
        User user = userWith(1, 90);

        expService.addExp(user, 40);

        assertEquals(2, user.getLevel());
        assertEquals(30, user.getExp());
    }

    @Test
    @DisplayName("EXP를 한 번에 많이 얻으면 여러 레벨이 오른다")
    void multipleLevelUps() {
        User user = userWith(1, 0);

        expService.addExp(user, 350); // Lv1 → 2 (100 사용) → 3 (200 사용), 50 남음

        assertEquals(3, user.getLevel());
        assertEquals(50, user.getExp());
    }

    @Test
    @DisplayName("만렙(100)에서는 더 이상 레벨이 오르지 않는다")
    void noLevelUpAtMaxLevel() {
        User user = userWith(ExpService.MAX_LEVEL, 0);

        boolean leveledUp = expService.addExp(user, 40);

        assertFalse(leveledUp);
        assertEquals(ExpService.MAX_LEVEL, user.getLevel());
    }
}
