package com.expensetracker.controller;

import com.expensetracker.dto.ExpenseRequest;
import com.expensetracker.exception.ExpenseNotFoundException;
import com.expensetracker.model.Expense;
import com.expensetracker.service.ExpenseService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web-layer tests hitting the HTTP endpoints via MockMvc, exercising
 * request routing, Bean Validation, JSON serialization, and GlobalExceptionHandler.
 */
@WebMvcTest(ExpenseController.class)
class ExpenseControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ExpenseService expenseService;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private Expense expense(String id, String title, double amount, String type, String category, LocalDate date) {
        Expense e = new Expense();
        e.setId(id);
        e.setTitle(title);
        e.setAmount(amount);
        e.setType(type);
        e.setCategory(category);
        e.setDate(date);
        return e;
    }

    @Test
    void addExpense_returns201AndBody() throws Exception {
        Expense saved = expense("exp-1", "Groceries", 45.50, "EXPENSE", "Food", LocalDate.of(2026, 7, 1));
        when(expenseService.addExpense(any(ExpenseRequest.class))).thenReturn(saved);

        Map<String, Object> payload = Map.of(
                "title", "Groceries",
                "amount", 45.50,
                "type", "EXPENSE",
                "category", "Food",
                "date", "2026-07-01"
        );

        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", is("exp-1")))
                .andExpect(jsonPath("$.title", is("Groceries")))
                .andExpect(jsonPath("$.type", is("EXPENSE")));
    }

    @Test
    void addExpense_missingTitle_returns400() throws Exception {
        Map<String, Object> payload = Map.of(
                "amount", 45.50,
                "type", "EXPENSE",
                "category", "Food",
                "date", "2026-07-01"
        );

        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Validation Failed")));
    }

    @Test
    void addExpense_negativeAmount_returns400() throws Exception {
        Map<String, Object> payload = Map.of(
                "title", "Refund",
                "amount", -10,
                "type", "EXPENSE",
                "category", "Food",
                "date", "2026-07-01"
        );

        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Validation Failed")));
    }

    @Test
    void filterByCategory_onlyReturnsMatchingExpenses() throws Exception {
        when(expenseService.getExpenses(Optional.of("Food"), Optional.empty()))
                .thenReturn(List.of(
                        expense("exp-1", "Groceries", 45.50, "EXPENSE", "Food", LocalDate.of(2026, 7, 1))
                ));

        mockMvc.perform(get("/api/expenses").param("category", "Food"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].category", is("Food")));
    }

    @Test
    void getTotal_overall_returnsSum() throws Exception {
        when(expenseService.getTotal(Optional.empty())).thenReturn(65.50);

        mockMvc.perform(get("/api/expenses/total"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total", is(65.50)));
    }

    @Test
    void deleteExpense_returns204() throws Exception {
        doNothing().when(expenseService).deleteExpense("exp-1");

        mockMvc.perform(delete("/api/expenses/{id}", "exp-1"))
                .andExpect(status().isNoContent());

        verify(expenseService).deleteExpense("exp-1");
    }

    @Test
    void deleteExpense_unknownId_returns404() throws Exception {
        doThrow(new ExpenseNotFoundException("not-a-real-id"))
                .when(expenseService).deleteExpense("not-a-real-id");

        mockMvc.perform(delete("/api/expenses/{id}", "not-a-real-id"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", is("Not Found")));
    }
}
