package com.community.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.community.model.lookup.Role;
import com.community.model.user.User;
import com.community.repository.BeneficiaryRepository;
import com.community.repository.UserRepository;
import com.community.view.BeneficiaryNeedView;

import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/api/beneficiary-needs")
public class BeneficiaryNeedController {
    private final BeneficiaryRepository beneficiaries;
    private final UserRepository users;

    public BeneficiaryNeedController(BeneficiaryRepository beneficiaries, UserRepository users) {
        this.beneficiaries = beneficiaries;
        this.users = users;
    }

    @GetMapping
    public List<BeneficiaryNeedView> openNeeds(HttpSession session) {
        Integer userId = AuthController.findCurrentUser(session, users)
                .filter(user -> Role.RESIDENT.equalsIgnoreCase(user.getRole().getName()))
                .map(User::getId)
                .orElse(null);
        return beneficiaries.findOpenNeedsForPublic(userId);
    }

    @PostMapping("/{id}/offers")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void offerToHelp(@PathVariable int id, HttpSession session) {
        User resident = requireResident(session);
        if (!beneficiaries.isNeedOpen(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Open beneficiary need not found");
        }
        if (!beneficiaries.createNeedOffer(id, resident.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "You have already offered to help, or this need is no longer open");
        }
    }

    private User requireResident(HttpSession session) {
        User user = AuthController.requireUser(session, users);
        if (!Role.RESIDENT.equalsIgnoreCase(user.getRole().getName())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Resident access is required to offer help");
        }
        return user;
    }
}
