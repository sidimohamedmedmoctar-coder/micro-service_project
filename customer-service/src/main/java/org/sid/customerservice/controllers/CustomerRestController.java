package org.sid.customerservice.controllers;

import org.sid.customerservice.entities.Customer;
import org.sid.customerservice.service.CustomerService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class CustomerRestController {
    private CustomerService customerService;
    public CustomerRestController(CustomerService customerService){
        this.customerService = customerService;
    }

    @GetMapping("/customers")
    @PreAuthorize("hasRole('CONSEILLER')")
    public List<Customer> getAllCustomers(){
        return customerService.getAllCustomers();
    }

    // Un client ne voit que sa propre fiche ; le chatbot passe par ebank-service (jeton transmis par OpenFeign)
    @GetMapping("/customers/{id}")
    @PreAuthorize("hasAnyRole('CONSEILLER','CHATBOT') or (hasRole('CLIENT') and principal.getClaim('customerId') == #id)")
    public Customer findCustomerById(@PathVariable Long id){
        return customerService.findCustomerById(id);
    }

    @PostMapping("/customers")
    @PreAuthorize("hasRole('CONSEILLER')")
    public Customer saveCustomer(@RequestBody Customer customer){
        return customerService.saveCustomer(customer);
    }

}
