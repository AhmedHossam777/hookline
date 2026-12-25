package dev.hookline.subscription;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.json.JsonCompareMode.STRICT;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:tc:postgresql:17:///hookline_test",
		"spring.datasource.username=test",
		"spring.datasource.password=test"
})
@AutoConfigureMockMvc
class SubscriptionTests {
	@Autowired
	private MockMvc mvc;

	@Test
	void updatesTheReceiverAndStatusButRejectsAnEventTypeChange() throws Exception {
		register("a", "paid", "warehouse", true).andExpect(status().isNoContent());
		register("a", "paid", "accounting", false).andExpect(status().isNoContent());
		register("a", "shipped", "warehouse", true).andExpect(status().isConflict());
		register("b", "paid", "warehouse", true).andExpect(status().isNoContent());

		mvc.perform(post("/internal/subscriptions/lookup").contentType(APPLICATION_JSON)
						.content("""
								{"ids":["a","missing","b","a"]}
								"""))
				.andExpect(status().isOk())
				.andExpect(content().json("""
						[
						  {"id":"b","active":true,"url":"http://127.0.0.1:8081/hooks/warehouse"},
						  {"id":"a","active":false,"url":"http://127.0.0.1:8081/hooks/accounting"}
						]
						""", STRICT));
	}

	@Test
	void listsOnlyActiveTargetsForTheRequestedTypeInIdOrder() throws Exception {
		register("z", "created", "warehouse", true).andExpect(status().isNoContent());
		register("x", "created", "accounting", true).andExpect(status().isNoContent());
		register("y", "created", "warehouse", false).andExpect(status().isNoContent());
		register("w", "cancelled", "warehouse", true).andExpect(status().isNoContent());

		mvc.perform(get("/internal/targets").param("type", "created"))
				.andExpect(status().isOk())
				.andExpect(content().json("""
						[
						  {"subscriptionId":"x","targetUrl":"http://127.0.0.1:8081/hooks/accounting"},
						  {"subscriptionId":"z","targetUrl":"http://127.0.0.1:8081/hooks/warehouse"}
						]
						""", STRICT));
	}

	@Test
	void distinguishesEmptyAndMissingIds() throws Exception {
		mvc.perform(post("/internal/subscriptions/lookup").contentType(APPLICATION_JSON)
						.content("{\"ids\":[]}"))
				.andExpect(status().isOk())
				.andExpect(content().json("[]", STRICT));
		mvc.perform(post("/internal/subscriptions/lookup").contentType(APPLICATION_JSON)
						.content("{}"))
				.andExpect(status().isBadRequest());
	}

	private ResultActions register(String id, String type, String receiver, boolean active) throws Exception {
		return mvc.perform(put("/subscriptions/{id}", id).contentType(APPLICATION_JSON)
				.content("""
						{"eventType":"%s","receiver":"%s","active":%s}
						""".formatted(type, receiver, active)));
	}
}
