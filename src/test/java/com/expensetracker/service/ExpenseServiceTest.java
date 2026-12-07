package com.expensetracker.service;

import com.expensetracker.dto.ExpenseRequest;
import com.expensetracker.dto.SummaryResponse;
import com.expensetracker.exception.ExpenseNotFoundException;
import com.expensetracker.model.Expense;
import com.expensetracker.repository.ExpenseRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    @Mock
    private ExpenseRepository repository;

    @InjectMocks
    private ExpenseService service;

    private ExpenseRequest request(String title, double amount, String type, String category, LocalDate date) {
        ExpenseRequest r = new ExpenseRequest();
        r.setTitle(title);
        r.setAmount(amount);
        r.setType(type);
        r.setCategory(category);
        r.setDate(date);
        return r;
    }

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
    void addExpense_generatesIdNormalizesAndPersists() {
        when(repository.save(any(Expense.class))).thenAnswer(inv -> inv.getArgument(0));

        Expense created = service.addExpense(
                request("  Groceries  ", 45.50, "expense", "  Food  ", LocalDate.of(2026, 7, 1)));

        assertNotNull(created.getId());
        assertEquals("Groceries", created.getTitle());
        assertEquals("EXPENSE", created.getType());
        assertEquals("Food", created.getCategory());
        verify(repository).save(created);
    }

    @Test
    void getExpenses_withNoFilter_returnsAll() {
        List<Expense> expected = List.of(
                expense("1", "Groceries", 45.50, "EXPENSE", "Food", LocalDate.of(2026, 7, 1)),
                expense("2", "Bus pass", 20.00, "EXPENSE", "Transport", LocalDate.of(2026, 7, 2))
        );
        when(repository.findAll()).thenReturn(expected);

        List<Expense> all = service.getExpenses(Optional.empty(), Optional.empty());

        assertEquals(2, all.size());
        verify(repository).findAll();
    }

    @Test
    void getExpenses_filtersByCategory() {
        List<Expense> foodExpenses = List.of(
                expense("1", "Groceries", 45.50, "EXPENSE", "Food", LocalDate.of(2026, 7, 1))
        );
        when(repository.findByCategory("food")).thenReturn(foodExpenses);

        List<Expense> result = service.getExpenses(Optional.of("food"), Optional.empty());

        assertEquals(1, result.size());
        assertEquals("Groceries", result.get(0).getTitle());
        verify(repository).findByCategory("food");
    }

    @Test
    void getExpenses_filtersByType() {
        List<Expense> incomes = List.of(
                expense("1", "Salary", 5000.00, "INCOME", "Salary", LocalDate.of(2026, 7, 1))
        );
        when(repository.findByType("INCOME")).thenReturn(incomes);

        List<Expense> result = service.getExpenses(Optional.empty(), Optional.of("INCOME"));

        assertEquals(1, result.size());
        assertEquals("Salary", result.get(0).getTitle());
        verify(repository).findByType("INCOME");
    }

    @Test
    void getExpenses_filtersByCategoryAndType() {
        when(repository.findAll()).thenReturn(List.of(
                expense("1", "Groceries", 45.50, "EXPENSE", "Food", LocalDate.of(2026, 7, 1)),
                expense("2", "Food Refund", 10.00, "INCOME", "Food", LocalDate.of(2026, 7, 2)),
                expense("3", "Bus pass", 20.00, "EXPENSE", "Transport", LocalDate.of(2026, 7, 3))
        ));

        List<Expense> result = service.getExpenses(Optional.of("food"), Optional.of("expense"));

        assertEquals(1, result.size());
        assertEquals("Groceries", result.get(0).getTitle());
    }

    @Test
    void getTotal_overall_sumsAllExpenses() {
        when(repository.findAll()).thenReturn(List.of(
                expense("1", "Groceries", 45.50, "EXPENSE", "Food", LocalDate.of(2026, 7, 1)),
                expense("2", "Bus pass", 20.00, "EXPENSE", "Transport", LocalDate.of(2026, 7, 2))
        ));

        double total = service.getTotal(Optional.empty());

        assertEquals(65.50, total, 0.001);
    }

    @Test
    void getTotal_byCategory_sumsOnlyThatCategory() {
        when(repository.findAll()).thenReturn(List.of(
                expense("1", "Groceries", 45.50, "EXPENSE", "Food", LocalDate.of(2026, 7, 1)),
                expense("2", "Dinner out", 30.00, "EXPENSE", "Food", LocalDate.of(2026, 7, 3)),
                expense("3", "Bus pass", 20.00, "EXPENSE", "Transport", LocalDate.of(2026, 7, 2))
        ));

        double foodTotal = service.getTotal(Optional.of("food"));

        assertEquals(75.50, foodTotal, 0.001);
    }

    @Test
    void getTotal_categoryWithNoExpenses_returnsZero() {
        when(repository.findAll()).thenReturn(List.of());

        double total = service.getTotal(Optional.of("Nonexistent"));

        assertEquals(0.0, total, 0.001);
    }

    @Test
    void deleteExpense_removesIt() {
        when(repository.existsById("exp-1")).thenReturn(true);

        service.deleteExpense("exp-1");

        verify(repository).deleteById("exp-1");
    }

    @Test
    void deleteExpense_unknownId_throwsNotFound() {
        when(repository.existsById("does-not-exist")).thenReturn(false);

        assertThrows(ExpenseNotFoundException.class,
                () -> service.deleteExpense("does-not-exist"));
        verify(repository, never()).deleteById(any());
    }

    @Test
    void getExpenseById_unknownId_throwsNotFound() {
        when(repository.findById("does-not-exist")).thenReturn(Optional.empty());

        assertThrows(ExpenseNotFoundException.class,
                () -> service.getExpenseById("does-not-exist"));
    }

    @Test
    void getSummary_returnsIncomeExpenseAndNetBalance() {
        when(repository.sumByType("INCOME")).thenReturn(5000.0);
        when(repository.sumByType("EXPENSE")).thenReturn(1250.0);

        SummaryResponse summary = service.getSummary();

        assertEquals(5000.0, summary.getTotalIncome(), 0.001);
        assertEquals(1250.0, summary.getTotalExpense(), 0.001);
        assertEquals(3750.0, summary.getNetBalance(), 0.001);
    }
}
