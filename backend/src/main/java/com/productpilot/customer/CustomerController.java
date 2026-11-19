package com.productpilot.customer;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
public class CustomerController {
    private final CustomerService customers;

    public CustomerController(CustomerService customers) {
        this.customers = customers;
    }

    @GetMapping("/api/workspaces/{workspaceId}/customers")
    public List<CustomerService.CustomerCard> list(@PathVariable UUID workspaceId, @RequestParam(required = false) String q) {
        return customers.list(workspaceId, q);
    }

    @GetMapping("/api/workspaces/{workspaceId}/customers/{customerId}")
    public CustomerService.CustomerDetail detail(@PathVariable UUID workspaceId, @PathVariable UUID customerId) {
        return customers.detail(workspaceId, customerId);
    }
}
