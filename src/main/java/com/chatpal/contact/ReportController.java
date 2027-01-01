package com.chatpal.contact;

import com.chatpal.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ReportController {

    public record ReportForm(@NotNull(message = "Choose a reason") ReportService.Reason reason,
            @Size(max = 500, message = "Use {max} characters or fewer") String note) {

        public ReportForm {
            note = note == null ? "" : note.strip();
        }
    }

    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    @PostMapping("/api/users/{id}/report")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void report(@AuthenticationPrincipal CurrentUser current, @PathVariable long id, @Valid @RequestBody ReportForm form) {
        reports.report(current.id(), id, form.reason(), form.note());
    }
}
