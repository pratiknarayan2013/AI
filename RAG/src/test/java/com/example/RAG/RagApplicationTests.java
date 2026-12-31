package com.example.RAG;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.service.Result;
import dev.langchain4j.store.embedding.EmbeddingStore;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "rag.bootstrap=false")
@AutoConfigureMockMvc
class RagApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private RagAssistant ragAssistant;

	@MockitoBean
	private EmbeddingStore<TextSegment> embeddingStore;

	@Test
	void contextLoads() {
	}

	@Test
	void chatEndpointReturnsAssistantAnswer() throws Exception {
		TextSegment segment = TextSegment.from("Company policy requires all employees to update their passwords every 90days.");
		Content content = Content.from(segment);
		Result<String> result = Result.<String>builder()
				.content("Employees must update passwords every 90 days.")
				.sources(List.of(content))
				.build();

		given(ragAssistant.chat("What does the policy document say?"))
				.willReturn(result);

		mockMvc.perform(post("/api/chat")
					.contentType("application/json")
					.content("{\"message\":\"What does the policy document say?\"}"))
				.andExpect(status().isOk())
				.andExpect(content().json("{\"answer\":\"Employees must update passwords every 90 days.\",\"sources\":[\"Company policy requires all employees to update their passwords every 90days.\"]}"));
	}

}


