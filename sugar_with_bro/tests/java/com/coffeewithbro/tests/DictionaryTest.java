package com.coffeewithbro.tests;

import com.coffeewithbro.coffee_with_bro.controller.DictionaryController;
import com.coffeewithbro.coffee_with_bro.service.DictionaryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DictionaryTest {
    private DictionaryService service;
    private MockMvc api;

    @BeforeEach
    void setup() {
        service = new DictionaryService();
        api = MockMvcBuilders.standaloneSetup(new DictionaryController(service)).build();
    }

    @Test
    void normalizesWhitespaceAndCaseInSuggestions() {
        var result = service.suggestWords("  he  ", 5);
        assertEquals("HE", result.query());
        assertEquals(List.of("HELLO", "HELP", "HERE"), result.suggestions());
        assertEquals(3, result.count());
    }

    @Test
    void nullAndBlankPrefixesReturnNoSuggestions() {
        for (String prefix : new String[] {null, "", "   "}) {
            var result = service.suggestWords(prefix, 5);
            assertEquals("", result.query());
            assertEquals(0, result.count());
            assertTrue(result.suggestions().isEmpty());
        }
    }

    @Test
    void unknownPrefixReturnsNoSuggestions() {
        assertTrue(service.suggestWords("ZZZZ", 5).suggestions().isEmpty());
    }

    @Test
    void respectsRequestedLimitAndAlphabeticalOrder() {
        var result = service.suggestWords("H", 2);
        assertEquals(List.of("HAVE", "HELLO"), result.suggestions());
        assertEquals(2, result.count());
    }

    @Test
    void clampsNonPositiveLimitsToOne() {
        assertEquals(List.of("HAVE"), service.suggestWords("H", 0).suggestions());
        assertEquals(List.of("HAVE"), service.suggestWords("H", -100).suggestions());
    }

    @Test
    void oversizedLimitStillReturnsOnlyMatchingUniqueWords() {
        var result = service.suggestWords("H", Integer.MAX_VALUE);
        assertEquals(List.of("HAVE", "HELLO", "HELP", "HERE", "HOME", "HOPE", "HOW"), result.suggestions());
        assertEquals(7, result.count());
    }

    @Test
    void validatesWholeWordsInsteadOfPrefixes() {
        assertTrue(service.isValidWord("  hello  "));
        assertFalse(service.isValidWord("HEL"));
        assertFalse(service.isValidWord("ZZZZ"));
        assertFalse(service.isValidWord(null));
        assertFalse(service.isValidWord("  "));
    }

    @Test
    void normalizationDoesNotDependOnMachineLocale() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertTrue(service.isValidWord("ice"));
            assertEquals(List.of("ICE", "ICED"), service.suggestWords("ice", 5).suggestions());
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    void httpSuggestReturnsExpectedJson() throws Exception {
        api.perform(get("/api/dictionary/suggest").param("prefix", "he").param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.query").value("HE"))
                .andExpect(jsonPath("$.count").value(2))
                .andExpect(jsonPath("$.suggestions[0]").value("HELLO"))
                .andExpect(jsonPath("$.suggestions[1]").value("HELP"));
    }

    @Test
    void httpSuggestDefaultsToEmptyResult() throws Exception {
        api.perform(get("/api/dictionary/suggest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0))
                .andExpect(jsonPath("$.suggestions").isEmpty());
    }

    @Test
    void httpRejectsNonNumericLimit() throws Exception {
        api.perform(get("/api/dictionary/suggest").param("prefix", "H").param("limit", "bad"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void httpValidationReportsKnownAndUnknownWords() throws Exception {
        api.perform(get("/api/dictionary/validate").param("word", "coffee"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.valid").value(true));
        api.perform(get("/api/dictionary/validate").param("word", "ZZZZ"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.valid").value(false));
        api.perform(get("/api/dictionary/validate"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.valid").value(false));
    }

    @Test
    void httpCountMatchesVocabularyAndRemainsStableAfterQueries() throws Exception {
        int size = service.getLexiconSize();
        assertTrue(size > 0);
        service.suggestWords("H", 1);
        service.isValidWord("HELLO");
        assertEquals(size, service.getLexiconSize());
        api.perform(get("/api/dictionary/count"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalWords").value(size));
    }
}
