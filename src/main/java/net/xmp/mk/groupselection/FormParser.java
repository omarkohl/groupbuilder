package net.xmp.mk.groupselection;

import java.io.IOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.apache.http.HttpHeaders;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClientBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;

import net.xmp.mk.groupselection.Participant.Language;

public class FormParser {

	private String apiToken;

	public FormParser(String apiToken) {
		this.apiToken = apiToken;
	}

	public Collection<Participant> parse() throws IOException {
		Map<String, Participant> participantNamesToParicipant = new HashMap<String, Participant>();
		try (CloseableHttpClient httpClient = HttpClientBuilder.create().build()) {
			HttpGet get = new HttpGet("https://api.tally.so/forms/nPaZy5/submissions");
			get.setHeader(HttpHeaders.CONTENT_TYPE, "application/json");
			get.setHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiToken);
//			CloseableHttpResponse response = httpClient.execute(get);
//			String result = EntityUtils.toString(response.getEntity());
			String result = "{\"page\":1,\"limit\":50,\"hasMore\":false,\"totalNumberOfSubmissionsPerFilter\":{\"all\":2,\"completed\":2,\"partial\":0},\"questions\":[{\"id\":\"PO6QAP\",\"type\":\"DROPDOWN\",\"title\":\"Who are you?\",\"isTitleModifiedByUser\":false,\"formId\":\"nPaZy5\",\"isDeleted\":false,\"numberOfResponses\":2,\"createdAt\":\"2025-10-20T19:45:58.000Z\",\"updatedAt\":\"2025-10-20T19:45:58.000Z\",\"fields\":[{\"uuid\":\"3edc322e-d899-48e5-a481-e66a716f7709\",\"type\":\"INPUT_FIELD\",\"questionType\":\"DROPDOWN\",\"blockGroupUuid\":\"3edc322e-d899-48e5-a481-e66a716f7709\",\"title\":\"Who are you?\"}]},{\"id\":\"EWXVPA\",\"type\":\"CHECKBOXES\",\"title\":\"If you could choose, who should be in your group?\",\"isTitleModifiedByUser\":false,\"formId\":\"nPaZy5\",\"isDeleted\":false,\"numberOfResponses\":2,\"createdAt\":\"2025-10-20T19:45:58.000Z\",\"updatedAt\":\"2025-10-20T19:45:58.000Z\",\"fields\":[{\"uuid\":\"108894fa-9b63-4057-8fd6-5e16435cc689\",\"type\":\"INPUT_FIELD\",\"questionType\":\"CHECKBOXES\",\"blockGroupUuid\":\"108894fa-9b63-4057-8fd6-5e16435cc689\",\"title\":\"If you could choose, who should be in your group?\"}]},{\"id\":\"lrAY5v\",\"type\":\"CHECKBOXES\",\"title\":\"If you could choose, who should NOT be in your group? (Max. 3)\",\"isTitleModifiedByUser\":false,\"formId\":\"nPaZy5\",\"isDeleted\":false,\"numberOfResponses\":2,\"createdAt\":\"2025-10-22T15:17:40.000Z\",\"updatedAt\":\"2025-10-22T15:17:40.000Z\",\"fields\":[{\"uuid\":\"d50213d4-2b2a-4fc7-9162-c49517d6199b\",\"type\":\"INPUT_FIELD\",\"questionType\":\"CHECKBOXES\",\"blockGroupUuid\":\"d50213d4-2b2a-4fc7-9162-c49517d6199b\",\"title\":\"If you could choose, who should NOT be in your group? (Max. 3)\"}]},{\"id\":\"RP4bgj\",\"type\":\"CHECKBOXES\",\"title\":\"Which discussion topics do you prefer?\",\"isTitleModifiedByUser\":false,\"formId\":\"nPaZy5\",\"isDeleted\":false,\"numberOfResponses\":2,\"createdAt\":\"2025-10-22T15:17:40.000Z\",\"updatedAt\":\"2025-10-22T15:17:40.000Z\",\"fields\":[{\"uuid\":\"6e96355f-6463-41d6-90d4-a74850f08587\",\"type\":\"INPUT_FIELD\",\"questionType\":\"CHECKBOXES\",\"blockGroupUuid\":\"6e96355f-6463-41d6-90d4-a74850f08587\",\"title\":\"Which discussion topics do you prefer?\"}]},{\"id\":\"oGB5px\",\"type\":\"MULTIPLE_CHOICE\",\"title\":\"Is there a language you STRONGLY prefer?\",\"isTitleModifiedByUser\":false,\"formId\":\"nPaZy5\",\"isDeleted\":false,\"numberOfResponses\":2,\"createdAt\":\"2025-10-22T15:17:40.000Z\",\"updatedAt\":\"2025-10-22T15:17:40.000Z\",\"fields\":[{\"uuid\":\"52548efb-c4ed-4b15-96bb-10231195e481\",\"type\":\"INPUT_FIELD\",\"questionType\":\"MULTIPLE_CHOICE\",\"blockGroupUuid\":\"52548efb-c4ed-4b15-96bb-10231195e481\",\"title\":\"Is there a language you STRONGLY prefer?\"}]}],\"submissions\":[{\"id\":\"zxgXYkE\",\"formId\":\"nPaZy5\",\"respondentId\":\"RGxv5oP\",\"isCompleted\":true,\"submittedAt\":\"2025-10-22T15:37:57.000Z\",\"createdAt\":\"2025-10-22T15:37:57.000Z\",\"updatedAt\":\"2025-10-22T15:37:57.000Z\",\"responses\":[{\"id\":\"g7eJM7N\",\"formId\":\"nPaZy5\",\"questionId\":\"PO6QAP\",\"respondentId\":\"RGxv5oP\",\"submissionId\":\"zxgXYkE\",\"sessionUuid\":\"7822181a-7824-414a-adc3-6837079fdde0\",\"answer\":[\"Luca\"],\"createdAt\":\"2025-10-22T15:37:57.000Z\",\"updatedAt\":\"2025-10-22T15:37:57.000Z\"},{\"id\":\"yENo9E0\",\"formId\":\"nPaZy5\",\"questionId\":\"EWXVPA\",\"respondentId\":\"RGxv5oP\",\"submissionId\":\"zxgXYkE\",\"sessionUuid\":\"7822181a-7824-414a-adc3-6837079fdde0\",\"answer\":[\"Aaliyah\"],\"createdAt\":\"2025-10-22T15:37:57.000Z\",\"updatedAt\":\"2025-10-22T15:37:57.000Z\"},{\"id\":\"XMr8WMO\",\"formId\":\"nPaZy5\",\"questionId\":\"lrAY5v\",\"respondentId\":\"RGxv5oP\",\"submissionId\":\"zxgXYkE\",\"sessionUuid\":\"7822181a-7824-414a-adc3-6837079fdde0\",\"answer\":[\"Mateo\"],\"createdAt\":\"2025-10-22T15:37:57.000Z\",\"updatedAt\":\"2025-10-22T15:37:57.000Z\"},{\"id\":\"8Pz6QPA\",\"formId\":\"nPaZy5\",\"questionId\":\"RP4bgj\",\"respondentId\":\"RGxv5oP\",\"submissionId\":\"zxgXYkE\",\"sessionUuid\":\"7822181a-7824-414a-adc3-6837079fdde0\",\"answer\":[\"Climate change\"],\"createdAt\":\"2025-10-22T15:37:57.000Z\",\"updatedAt\":\"2025-10-22T15:37:57.000Z\"},{\"id\":\"0J7Z6JZ\",\"formId\":\"nPaZy5\",\"questionId\":\"oGB5px\",\"respondentId\":\"RGxv5oP\",\"submissionId\":\"zxgXYkE\",\"sessionUuid\":\"7822181a-7824-414a-adc3-6837079fdde0\",\"answer\":[\"German\"],\"createdAt\":\"2025-10-22T15:37:57.000Z\",\"updatedAt\":\"2025-10-22T15:37:57.000Z\"}]},{\"id\":\"ODr1468\",\"formId\":\"nPaZy5\",\"respondentId\":\"ODad77R\",\"isCompleted\":true,\"submittedAt\":\"2025-10-22T15:26:28.000Z\",\"createdAt\":\"2025-10-22T15:26:28.000Z\",\"updatedAt\":\"2025-10-22T15:26:28.000Z\",\"responses\":[{\"id\":\"6OeAMxO\",\"formId\":\"nPaZy5\",\"questionId\":\"PO6QAP\",\"respondentId\":\"ODad77R\",\"submissionId\":\"ODr1468\",\"sessionUuid\":\"b5468f4e-75f8-4d32-bb54-e078e19f5875\",\"answer\":[\"Omar\"],\"createdAt\":\"2025-10-22T15:26:28.000Z\",\"updatedAt\":\"2025-10-22T15:26:28.000Z\"},{\"id\":\"7Vb1MZ9\",\"formId\":\"nPaZy5\",\"questionId\":\"EWXVPA\",\"respondentId\":\"ODad77R\",\"submissionId\":\"ODr1468\",\"sessionUuid\":\"b5468f4e-75f8-4d32-bb54-e078e19f5875\",\"answer\":[\"Diego\",\"Fatima\",\"Zara\"],\"createdAt\":\"2025-10-22T15:26:28.000Z\",\"updatedAt\":\"2025-10-22T15:26:28.000Z\"},{\"id\":\"b89KvO2\",\"formId\":\"nPaZy5\",\"questionId\":\"lrAY5v\",\"respondentId\":\"ODad77R\",\"submissionId\":\"ODr1468\",\"sessionUuid\":\"b5468f4e-75f8-4d32-bb54-e078e19f5875\",\"answer\":[\"Sakura\",\"Mateo\"],\"createdAt\":\"2025-10-22T15:26:28.000Z\",\"updatedAt\":\"2025-10-22T15:26:28.000Z\"},{\"id\":\"AqKAy8W\",\"formId\":\"nPaZy5\",\"questionId\":\"RP4bgj\",\"respondentId\":\"ODad77R\",\"submissionId\":\"ODr1468\",\"sessionUuid\":\"b5468f4e-75f8-4d32-bb54-e078e19f5875\",\"answer\":[\"AI safety\"],\"createdAt\":\"2025-10-22T15:26:28.000Z\",\"updatedAt\":\"2025-10-22T15:26:28.000Z\"},{\"id\":\"BQKA0BA\",\"formId\":\"nPaZy5\",\"questionId\":\"oGB5px\",\"respondentId\":\"ODad77R\",\"submissionId\":\"ODr1468\",\"sessionUuid\":\"b5468f4e-75f8-4d32-bb54-e078e19f5875\",\"answer\":[\"English\"],\"createdAt\":\"2025-10-22T15:26:28.000Z\",\"updatedAt\":\"2025-10-22T15:26:28.000Z\"}]}]}";
			JsonMapper mapper = JsonMapper.builder().build();
			JsonNode root = mapper.readTree(result);
			List<HashMap<String, String>> questions = mapper.readValue(root.get("questions").toString(), List.class);
			String nameId = "";
			String friendsId = "";
			String enemiesId = "";
			String topicsId = "";
			String languageId = "";
			for (HashMap<String, String> question : questions) {
				String id = question.get("id");
				String title = question.get("title");
				switch (title) {
				case "Who are you?":
					nameId = id;
					break;
				case "If you could choose, who should be in your group?":
					friendsId = id;
					break;
				case "If you could choose, who should NOT be in your group? (Max. 3)":
					enemiesId = id;
					break;
				case "Which discussion topics do you prefer?":
					topicsId = id;
					break;
				case "Is there a language you STRONGLY prefer?":
					languageId = id;
					break;
				}
			}
			List<HashMap<String, String>> submissions = mapper.readValue(root.get("submissions").toString(),
					List.class);
			Map<String, List<String>> participantToFriends = new HashMap<String, List<String>>();
			Map<String, List<String>> participantToEnemies = new HashMap<String, List<String>>();
			for (HashMap submission : submissions) {
				List<Map> responses = (List<Map>) submission.get("responses");
				String name = "";
				List<String> friends = null;
				List<String> enemies = null;
				List<String> topics = null;
				Language language = null;
				for (Map response : responses) {
					String questionId = (String) response.get("questionId");
					List<String> answerArray = (List<String>) response.get("answer");
					if (nameId.equals(questionId)) {
						name = answerArray.get(0);
					} else if (friendsId.equals(questionId)) {
						friends = answerArray;
					} else if (enemiesId.equals(questionId)) {
						enemies = answerArray;
					} else if (topicsId.equals(questionId)) {
						topics = answerArray;
					} else if (languageId.equals(questionId)) {
						switch (answerArray.size() > 0 ? answerArray.get(0) : "") {
						case "English":
							language = Language.ENGLISH;
							break;
						case "German":
							language = Language.GERMAN;
							break;
						default:
							language = Language.BOTH;
						}
					}
				}
				Participant newParticipant = new Participant(name, language);
				newParticipant.addPreferredTopics(topics);
				participantNamesToParicipant.put(name, newParticipant);
				participantToFriends.put(name, friends);
				participantToEnemies.put(name, enemies);
			}
			for (Participant participant : participantNamesToParicipant.values()) {
				List<Participant> participantFriends = participantToFriends.get(participant.name()).stream()
						.map(name -> participantNamesToParicipant.get(name)).collect(Collectors.toList());
				List<Participant> participantEnemies = participantToEnemies.get(participant.name()).stream()
						.map(name -> participantNamesToParicipant.get(name)).collect(Collectors.toList());
				participant.addFriends(participantFriends);
				participant.addEnemies(participantEnemies);
			}
		}
		return participantNamesToParicipant.values();
	}
}
