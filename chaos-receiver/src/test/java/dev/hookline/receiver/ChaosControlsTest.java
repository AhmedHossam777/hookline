package dev.hookline.receiver;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("chaos")
class ChaosControlsTest {
	@Autowired MockMvc mvc;
	@Autowired ReceiverModes modes;

	@AfterEach
	void restore() {
		modes.reset("warehouse");
		modes.reset("accounting");
	}

	@Test
	void changingOneReceiverLeavesTheOtherAlone() throws Exception {
		hook("warehouse", 204);
		hook("accounting", 503);
		mvc.perform(put("/lab/receivers/accounting").param("mode", "FAST"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("accounting"))
				.andExpect(jsonPath("$.mode").value("FAST"));
		hook("accounting", 204);
		hook("warehouse", 204);
		mvc.perform(delete("/lab/receivers/accounting"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.mode").value("FAIL"));
		hook("accounting", 503);
	}

	@Test
	void delaysAreBoundedAndVisible() throws Exception {
		mvc.perform(put("/lab/receivers/accounting").param("mode", "SLOW"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.delayMs").value(750));
		mvc.perform(put("/lab/receivers/accounting").param("mode", "HANG"))
				.andExpect(status().isOk());
		mvc.perform(get("/lab/receivers/accounting"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.delayMs").value(5000))
				.andExpect(jsonPath("$.plannedStatus").value(204));
		mvc.perform(get("/lab/receivers/warehouse"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.mode").value("FAST"))
				.andExpect(jsonPath("$.delayMs").value(0));
	}

	@Test
	void invalidControlsCannotChangeTheDefault() throws Exception {
		mvc.perform(put("/lab/receivers/accounting").param("mode", "FOREVER"))
				.andExpect(status().isBadRequest());
		mvc.perform(put("/lab/receivers/unknown").param("mode", "FAST"))
				.andExpect(status().isNotFound());
		hook("unknown", 404);
		hook("accounting", 503);
	}

	private void hook(String name, int expected) throws Exception {
		mvc.perform(post("/hooks/{name}", name).contentType(APPLICATION_JSON)
						.content("{\"eventId\":\"test-1\"}"))
				.andExpect(status().is(expected));
	}
}
