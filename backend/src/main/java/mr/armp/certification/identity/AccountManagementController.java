package mr.armp.certification.identity;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
class AccountManagementController {

    private final AccountManagement accounts;

    AccountManagementController(AccountManagement accounts) {
        this.accounts = accounts;
    }

    @GetMapping
    List<AccountManagement.Account> list(@AuthenticationPrincipal AccountAuthentication.Profile actor,
                                         @RequestParam String role, @RequestParam(defaultValue = "0") int page) {
        return accounts.list(actor.role(), role, page);
    }

    @GetMapping("/{id}")
    AccountManagement.Account read(@AuthenticationPrincipal AccountAuthentication.Profile actor, @PathVariable UUID id) {
        return accounts.read(actor.role(), id.toString());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    AccountManagement.Account create(@AuthenticationPrincipal AccountAuthentication.Profile actor,
                                     @RequestBody AccountManagement.Creation input) {
        return accounts.create(actor, input);
    }

    @PatchMapping("/{id}")
    AccountManagement.Account edit(@AuthenticationPrincipal AccountAuthentication.Profile actor, @PathVariable UUID id,
                                   @RequestBody AccountManagement.Details input) {
        return accounts.edit(actor, id.toString(), input);
    }

    @PostMapping("/{id}/disable")
    AccountManagement.Account disable(@AuthenticationPrincipal AccountAuthentication.Profile actor, @PathVariable UUID id) {
        return accounts.transition(actor, id.toString(), AccountManagement.Action.DISABLE, null);
    }

    @PostMapping("/{id}/unlock")
    AccountManagement.Account unlock(@AuthenticationPrincipal AccountAuthentication.Profile actor, @PathVariable UUID id) {
        return accounts.transition(actor, id.toString(), AccountManagement.Action.UNLOCK, null);
    }

    @PostMapping("/{id}/reset-password")
    AccountManagement.Account reset(@AuthenticationPrincipal AccountAuthentication.Profile actor, @PathVariable UUID id,
                                    @RequestBody PasswordChange input) {
        return accounts.transition(actor, id.toString(), AccountManagement.Action.RESET, input.password());
    }

    @PostMapping("/{id}/reactivate")
    AccountManagement.Account reactivate(@AuthenticationPrincipal AccountAuthentication.Profile actor, @PathVariable UUID id,
                                         @RequestBody PasswordChange input) {
        return accounts.transition(actor, id.toString(), AccountManagement.Action.REACTIVATE, input.password());
    }

    record PasswordChange(String password) {}
}
