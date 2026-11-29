package mr.armp.certification.identity;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
class AuthenticationController {

    private final AccountAuthentication accounts;
    private final AccountManagement management;

    AuthenticationController(AccountAuthentication accounts, AccountManagement management) {
        this.accounts = accounts;
        this.management = management;
    }

    @GetMapping("/csrf")
    CsrfToken csrf(CsrfToken token) {
        return token;
    }

    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Void> login(@RequestBody LoginRequest credentials, HttpServletRequest request,
                               HttpServletResponse response) {
        var login = accounts.login(credentials.username(), credentials.password());
        if (login == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        request.getSession().setAttribute(IdentitySecurity.LOGIN_SESSION, login);
        request.changeSessionId();
        new HttpSessionCsrfTokenRepository().saveToken(null, request, response);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/me")
    AccountManagement.Account me(@AuthenticationPrincipal AccountAuthentication.Profile profile) {
        return management.ownProfile(profile);
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(HttpServletRequest request, @AuthenticationPrincipal AccountAuthentication.Profile profile) {
        accounts.logout(profile);
        request.getSession(false).invalidate();
        return ResponseEntity.noContent().build();
    }

    record LoginRequest(String username, String password) {}
}
