package org.sid.customerservice.mcp;

import org.sid.customerservice.entities.Customer;
import org.sid.customerservice.service.CustomerService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

// Fonctionnalités de customer-service exposées aux agents IA via MCP (Streamable HTTP : /mcp)
@Component
public class CustomerMcpTools {
    private final CustomerService customerService;

    public CustomerMcpTools(CustomerService customerService) {
        this.customerService = customerService;
    }

    @Tool(description = "Retourne la liste de tous les clients de la banque (id, nom, email)")
    public List<Customer> getAllCustomers() {
        return customerService.getAllCustomers();
    }

    @Tool(description = "Retourne un client de la banque à partir de son identifiant")
    public Customer getCustomerById(@ToolParam(description = "Identifiant du client") Long id) {
        return customerService.findCustomerById(id);
    }
}
