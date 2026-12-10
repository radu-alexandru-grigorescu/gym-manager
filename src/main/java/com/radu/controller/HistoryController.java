package com.radu.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.radu.exception.BadResourceException;
import com.radu.exception.ResourceNotFoundException;
import com.radu.model.History;
import com.radu.service.HistoryService;

/** History entries are created through POST /api/members/{id}/renew. HistoryService validates them. */
@RestController
@RequestMapping("/api/history")
public class HistoryController {

    private final HistoryService historyService;

    public HistoryController(HistoryService historyService) {
        this.historyService = historyService;
    }

    @GetMapping
    public PageResponse<History> list(@RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "10") int size) {
        return new PageResponse<>(historyService.findAll(page, size), historyService.count(), page, size);
    }

    @GetMapping("/{id}")
    public History get(@PathVariable long id) throws ResourceNotFoundException {
        return historyService.findById(id);
    }

    @PutMapping("/{id}")
    public History update(@PathVariable long id, @RequestBody History history)
            throws BadResourceException, ResourceNotFoundException {
        history.setId(id);
        return historyService.update(history);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) throws ResourceNotFoundException {
        historyService.deleteById(id);
    }
}
