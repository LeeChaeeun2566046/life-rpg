package liferpg.controller;

import liferpg.model.Ability;
import liferpg.model.User;
import liferpg.service.ExpService;
import liferpg.service.QuestService;

/**
 * 메인 화면(MainScreen)의 요청을 받아 Service에 전달하는 컨트롤러.
 * 화면은 계산하지 않고, 여기서 받은 값만 보여준다.
 */
public class MainController {
	private final User user;
	private final ExpService expService;
	private final QuestService questService;

	public MainController(User user, ExpService expService, QuestService questService) {
		this.user = user;
		this.expService = expService;
		this.questService = questService;
	}

	public String getNickname() {
		return user.getNickname();
	}

	public int getLevel() {
		return user.getLevel();
	}

	public int getExp() {
		return user.getExp();
	}

	public int getRequiredExp() {
		return expService.getRequiredExp(user.getLevel());
	}

	// 능력치 비율(%) : 예) getAbilityPercent(Ability.INTELLIGENCE) -> 40
	public int getAbilityPercent(String abilityName) {
		return questService.getAbilityPercent(user, abilityName);
	}

	// 능력치 포인트(완료한 횟수)
	public int getAbilityPoints(String abilityName) {
		return user.getAbilityPoints().getOrDefault(abilityName, 0);
	}

	public int getIntelligence() {
		return getAbilityPoints(Ability.INTELLIGENCE);
	}

	public int getStamina() {
		return getAbilityPoints(Ability.STAMINA);
	}

	public int getCleanliness() {
		return getAbilityPoints(Ability.CLEANLINESS);
	}
}
