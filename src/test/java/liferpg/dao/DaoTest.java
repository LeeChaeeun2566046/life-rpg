package liferpg.dao;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.List;

import liferpg.connector.DatabaseConnector;
import liferpg.model.Quest;
import liferpg.model.QuestSet;
import liferpg.model.User;

public class DaoTest {
    public static void main(String[] args) throws FileNotFoundException, IOException {
        // DB 연결 창 도입 이후: db.properties 값으로 먼저 접속 정보를 주입해야 함
        java.util.Properties p = DatabaseConnector.loadDefaults();
        DatabaseConnector.configure(p.getProperty("user"), p.getProperty("password"), p.getProperty("url"));

        DatabaseConnector dc = new DatabaseConnector();
        QuestDao questDao = new QuestDao(dc);
        QuestsetDao questsetDao = new QuestsetDao(dc);
        UserDao userDao = new UserDao(dc);
        
        System.out.println("=========questset_id = null 인 quest 추가================");
        Quest quest1 = new Quest();
        quest1.setUserId(2);
        quest1.setTitle("make pancakes");
        quest1.setQuestsetId(null);   // NullPointerException 이 발생할 수 있음
        quest1.setDueDate("2027-09-09");  // String 으로 입력할때도 동작하도록 setDueDate 오버로딩
        quest1.setCategory("운동");
        quest1.setCompleted(false);
        quest1.setDifficulty(10);
        questDao.insertQuest(quest1);  // 에러 발생하는지 확인
        /*
         * Exception in thread "main" java.lang.NullPointerException: 
         * Cannot invoke "java.lang.Integer.intValue()" 
         * because the return value of "liferpg.model.Quest.getQuestsetId()" is null
         * 
         * try catch 로 묶어주고 다시 돌려봄
         * 에러 여전히 나고 quest를 insert하지 못했지만 아까와는 다르게 프로그램이 종료되지 않고 아래 코드까지 다 돌아감
         * 
         * if 문으로 잡아줌.
         */
        
        
        
        
        System.out.println(questDao.findDifficulty(1));
        System.out.println(questDao.findCategory(1));
        System.out.println(questDao.findQuestsetId(1));
        List<Quest> allQuests = questDao.findAll();
        
        System.out.println("=====전체 quest 목록=========");
        allQuests.forEach((Quest q) -> System.out.println(q.getTitle()));
        System.out.println("========================");
        
        List<Integer> questByQuestset = questDao.findAllByQuestsetId(1);
        questByQuestset.forEach((Integer questId) -> {
			try {
				System.out.println(questDao.findByQuestId(questId).getTitle());
			} catch (IOException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			}
		});
        System.out.println("===========userId=1 사용자의 quest 목록============");
        List<Integer> usersQuest = questDao.findAllByUserId(1); 
        for (Integer questId : usersQuest) {
        	Quest quest = questDao.findByQuestId(questId);
        	System.out.println(quest.getTitle()+ " "+ quest.getCategory());
        }
        System.out.println("=======================");
        
        System.out.println("id=2인 quest의 title: "+questDao.findByQuestId(2).getTitle());
        
        
        List<QuestSet> allQuestsets = questsetDao.findAll();
        System.out.println("==============all questset start dates==============");
        for (QuestSet qs : allQuestsets) {
        	System.out.println(qs.getStartDate());
        }
         
        // questset에 title 필드를 추가해야 할 것 같아. 
        
        List<QuestSet> allCompleted = questsetDao.findCompleted(true);
        System.out.println("===========all questsets that are completed=============");
        for(QuestSet qs: allCompleted) {
        	System.out.println(qs.getRepeatNum()+" = "+qs.getCompletedNum());
        }
        
        List<Integer> usersQuestsets = questsetDao.findAllByUserId(1);
        System.out.println("==========all questsets of userId=1==============");
        System.out.println("questsetId | userId | startDate");
        
        for(Integer qsId: usersQuestsets) {
        	QuestSet qs = questsetDao.findById(qsId);	 
        	System.out.println(qs.getQuestsetId()+" |  "+qs.getUserId()+" | "+qs.getStartDate());
        }
        
        QuestSet qs = questsetDao.findById(2);
        System.out.println("=========questset whose id=2 ==========");
        System.out.println(qs.getStartDate()+" "+ qs.getQuestsetId());
        
        List<User> allUsers = userDao.findAll(); 
        System.out.println("==============all users================");
        for (User user: allUsers) {
        	System.out.println(user.getNickname());
        }
        
        User user1 = new User();
        user1.setNickname("samantha");
        user1.setExp(60);
        user1.setLevel(3);
        user1.setCompletedCount(4);
        userDao.insertUser(user1);
        
        userDao.updateExp(1, 1000);
        userDao.updateLevel(2, 400);
        
        
        System.out.println("==========각 테이블에서 delete 잘 되는지 확인 ==============");
        User user2 = new User();
        user2.setNickname("thomas");
        user2.setExp(20);
        user2.setLevel(2);
        user2.setCompletedCount(4);
        userDao.insertUser(user2);
 
        
        Quest quest2 = new Quest();
        quest2.setUserId(user2.getUserId());
        quest2.setTitle("call grandpa");
        quest2.setQuestsetId(null);    
        quest2.setDueDate("2026-12-25");  
        quest2.setCategory("연락");
        quest2.setCompleted(false);
        quest2.setDifficulty(10);
        questDao.insertQuest(quest2);
        
        userDao.deleteUser(user2.getUserId()); // quest2도 자동으로 지워져야 함
        questDao.deleteQuest(quest2.getQuestId());
        questDao.deleteQuest(quest1.getQuestId());
        questsetDao.deleteQuestset(qs.getQuestsetId());
     }
}
