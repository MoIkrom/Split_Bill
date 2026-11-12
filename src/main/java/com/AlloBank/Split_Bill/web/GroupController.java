package com.AlloBank.Split_Bill.web;

import com.AlloBank.Split_Bill.domain.BillGroup;
import com.AlloBank.Split_Bill.domain.Expense;
import com.AlloBank.Split_Bill.domain.Payment;
import com.AlloBank.Split_Bill.dto.*;
import com.AlloBank.Split_Bill.service.GroupService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/groups")
public class GroupController {

    private final GroupService service;

    public GroupController(GroupService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<GroupResponse> createGroup(@Valid @RequestBody CreateGroupRequest request) {
        BillGroup group = service.createGroup(request);
        return ResponseEntity.created(URI.create("/api/groups/" + group.getId()))
                .body(GroupResponse.from(group));
    }

    @GetMapping("/{groupId}")
    public GroupResponse getGroup(@PathVariable String groupId) {
        return GroupResponse.from(service.getGroup(groupId));
    }

    @PostMapping("/{groupId}/expenses")
    public ResponseEntity<ExpenseResponse> addExpense(@PathVariable String groupId,
                                                      @Valid @RequestBody CreateExpenseRequest request) {
        Expense expense = service.addExpense(groupId, request);
        return ResponseEntity.created(URI.create("/api/groups/" + groupId + "/expenses/" + expense.id()))
                .body(ExpenseResponse.from(expense));
    }

    @GetMapping("/{groupId}/expenses")
    public List<ExpenseResponse> listExpenses(@PathVariable String groupId) {
        return service.listExpenses(groupId).stream().map(ExpenseResponse::from).toList();
    }

    @PostMapping("/{groupId}/payments")
    public ResponseEntity<PaymentResponse> recordPayment(@PathVariable String groupId,
                                                         @Valid @RequestBody CreatePaymentRequest request) {
        Payment payment = service.recordPayment(groupId, request);
        return ResponseEntity.created(URI.create("/api/groups/" + groupId + "/payments/" + payment.id()))
                .body(PaymentResponse.from(payment));
    }

    @GetMapping("/{groupId}/payments")
    public List<PaymentResponse> listPayments(@PathVariable String groupId) {
        return service.listPayments(groupId).stream().map(PaymentResponse::from).toList();
    }

    @GetMapping("/{groupId}/settlement")
    public SettlementResponse settlement(@PathVariable String groupId) {
        return SettlementResponse.from(service.settle(groupId));
    }

    @GetMapping("/{groupId}/activity")
    public List<ActivityResponse> activity(@PathVariable String groupId) {
        return service.activity(groupId).stream().map(ActivityResponse::from).toList();
    }
}
