package com.radu.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.radu.exception.BadResourceException;
import com.radu.exception.ResourceAlreadyExistsException;
import com.radu.exception.ResourceNotFoundException;
import com.radu.model.Subscription;
import com.radu.service.SubscriptionService;

@RestController
@RequestMapping("/api/subscriptions")
public class SubscriptionController {

    @Autowired
    private SubscriptionService subscriptionService;

    @GetMapping
    public PageResponse<Subscription> list(@RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "10") int size) {
        return new PageResponse<>(subscriptionService.findAll(page, size), subscriptionService.count(), page, size);
    }

    @GetMapping("/all")
    public List<Subscription> all() {
        return subscriptionService.findAll();
    }

    @GetMapping("/{id}")
    public Subscription get(@PathVariable long id) throws ResourceNotFoundException {
        return subscriptionService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Subscription create(@RequestBody Subscription subscription)
            throws BadResourceException, ResourceAlreadyExistsException {
        subscription.setId(null);
        return subscriptionService.save(subscription);
    }

    @PutMapping("/{id}")
    public Subscription update(@PathVariable long id, @RequestBody Subscription subscription)
            throws BadResourceException, ResourceNotFoundException {
        subscription.setId(id);
        subscriptionService.update(subscription);
        return subscription;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) throws ResourceNotFoundException {
        subscriptionService.deleteById(id);
    }
}
