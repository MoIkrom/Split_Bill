package com.AlloBank.Split_Bill.web;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SplitBillApiTest {

    @Autowired
    MockMvc mvc;

    private ResultActions postJson(String path, String json) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private String createGroup() throws Exception {
        String body = postJson("/api/groups", """
                {"name": "Trip", "participants": ["Alice", "Bob", "Carol"]}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.participants.length()").value(3))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private void aliceBuysDinner(String groupId) throws Exception {
        postJson("/api/groups/" + groupId + "/expenses", """
                {"description": "Dinner", "paid_by": "Alice", "amount": 90.00}
                """).andExpect(status().isCreated());
    }

    @Test
    void settlementShowsWhoOwesWhom_andTheServiceChargeForMoikrom() throws Exception {
        String id = createGroup();
        aliceBuysDinner(id);

        mvc.perform(get("/api/groups/" + id + "/settlement"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total_spent").value(90.0))
                .andExpect(jsonPath("$.service_charge_pct").value(6))
                .andExpect(jsonPath("$.service_charge_amount").value(5.4))
                .andExpect(jsonPath("$.balances.Alice").value(60.0))
                .andExpect(jsonPath("$.transfers.length()").value(2))
                .andExpect(jsonPath("$.transfers[0].from").value("Bob"))
                .andExpect(jsonPath("$.transfers[0].to").value("Alice"))
                .andExpect(jsonPath("$.transfers[0].amount").value(30.0))
                .andExpect(jsonPath("$.summary[0]").value("Bob owes Alice 30.00"));
    }

    @Test
    void percentageSplit() throws Exception {
        String id = createGroup();

        postJson("/api/groups/" + id + "/expenses", """
                {"description": "Villa", "paid_by": "Alice", "amount": 100.00, "split_type": "PERCENTAGE",
                 "splits": {"Alice": 50, "Bob": 30, "Carol": 20}}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.split_type").value("PERCENTAGE"))
                .andExpect(jsonPath("$.shares.Bob").value(30.0));

        mvc.perform(get("/api/groups/" + id + "/settlement"))
                .andExpect(jsonPath("$.transfers[0].from").value("Bob"))
                .andExpect(jsonPath("$.transfers[0].amount").value(30.0));
    }

    @Test
    void exactSplitAndSubsetEqualSplit() throws Exception {
        String id = createGroup();

        postJson("/api/groups/" + id + "/expenses", """
                {"description": "Taxi", "paid_by": "Bob", "amount": 50.00, "split_type": "EXACT",
                 "splits": {"Alice": 10, "Bob": 15, "Carol": 25}}
                """).andExpect(status().isCreated());

        postJson("/api/groups/" + id + "/expenses", """
                {"description": "Beer", "paid_by": "Carol", "amount": 20.00, "split_among": ["Bob", "Carol"]}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.shares.Bob").value(10.0))
                .andExpect(jsonPath("$.shares.Alice").doesNotExist());

        mvc.perform(get("/api/groups/" + id + "/expenses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void payments_updateTheSettlement_andAreRejectedWhenTheyDoNotFit() throws Exception {
        String id = createGroup();
        aliceBuysDinner(id);

        postJson("/api/groups/" + id + "/payments", """
                {"from": "Bob", "to": "Alice", "amount": 30.00, "note": "cash"}
                """).andExpect(status().isCreated());

        mvc.perform(get("/api/groups/" + id + "/settlement"))
                .andExpect(jsonPath("$.transfers.length()").value(1))
                .andExpect(jsonPath("$.transfers[0].from").value("Carol"))
                .andExpect(jsonPath("$.total_spent").value(90.0));

        // Carol only owes 30.00
        postJson("/api/groups/" + id + "/payments", """
                {"from": "Carol", "to": "Alice", "amount": 40.00}
                """).andExpect(status().isConflict());
        // Bob already settled up, Alice is a creditor
        postJson("/api/groups/" + id + "/payments", """
                {"from": "Bob", "to": "Alice", "amount": 1.00}
                """).andExpect(status().isConflict());
        postJson("/api/groups/" + id + "/payments", """
                {"from": "Alice", "to": "Carol", "amount": 5.00}
                """).andExpect(status().isConflict());

        postJson("/api/groups/" + id + "/payments", """
                {"from": "Carol", "to": "Alice", "amount": 30.00}
                """).andExpect(status().isCreated());

        mvc.perform(get("/api/groups/" + id + "/settlement"))
                .andExpect(jsonPath("$.transfers.length()").value(0));
        mvc.perform(get("/api/groups/" + id + "/payments"))
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void activityLogListsExpensesAndPaymentsInOrder() throws Exception {
        String id = createGroup();
        aliceBuysDinner(id);
        postJson("/api/groups/" + id + "/payments", """
                {"from": "Bob", "to": "Alice", "amount": 30.00}
                """).andExpect(status().isCreated());

        mvc.perform(get("/api/groups/" + id + "/activity"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].type").value("EXPENSE_ADDED"))
                .andExpect(jsonPath("$[0].at").exists())
                .andExpect(jsonPath("$[1].type").value("PAYMENT_RECORDED"))
                .andExpect(jsonPath("$[1].description").value("Bob paid Alice 30.00"));
    }

    @Test
    void invalidInputIsRejectedWith400() throws Exception {
        String id = createGroup();
        String expenses = "/api/groups/" + id + "/expenses";

        // percentages do not add up to 100
        postJson(expenses, """
                {"description": "x", "paid_by": "Alice", "amount": 10, "split_type": "PERCENTAGE",
                 "splits": {"Alice": 60, "Bob": 30}}
                """).andExpect(status().isBadRequest());
        // exact shares do not add up to the amount
        postJson(expenses, """
                {"description": "x", "paid_by": "Alice", "amount": 10, "split_type": "EXACT",
                 "splits": {"Alice": 4, "Bob": 4}}
                """).andExpect(status().isBadRequest());
        // payer is not in the group
        postJson(expenses, """
                {"description": "x", "paid_by": "Mallory", "amount": 10}
                """).andExpect(status().isBadRequest());
        // more than 2 decimals
        postJson(expenses, """
                {"description": "x", "paid_by": "Alice", "amount": 10.005}
                """).andExpect(status().isBadRequest());
        // negative amount
        postJson(expenses, """
                {"description": "x", "paid_by": "Alice", "amount": -5}
                """).andExpect(status().isBadRequest());
        // unknown split type
        postJson(expenses, """
                {"description": "x", "paid_by": "Alice", "amount": 10, "split_type": "RANDOM"}
                """).andExpect(status().isBadRequest());
        // mixing fields of different split types
        postJson(expenses, """
                {"description": "x", "paid_by": "Alice", "amount": 10, "split_among": ["Bob"],
                 "split_type": "EXACT", "splits": {"Alice": 10}}
                """).andExpect(status().isBadRequest());
        // paying yourself
        postJson("/api/groups/" + id + "/payments", """
                {"from": "Alice", "to": "alice", "amount": 5}
                """).andExpect(status().isBadRequest());
    }

    @Test
    void invalidGroupsAndUnknownIdsAreRejected() throws Exception {
        postJson("/api/groups", """
                {"name": "", "participants": ["Solo"]}
                """).andExpect(status().isBadRequest());
        postJson("/api/groups", """
                {"name": "Dupes", "participants": ["Ann", "ann"]}
                """).andExpect(status().isBadRequest());

        mvc.perform(get("/api/groups/does-not-exist")).andExpect(status().isNotFound());
        mvc.perform(get("/api/groups/does-not-exist/settlement")).andExpect(status().isNotFound());
    }
}
