package app.taza.enrollment;

import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PublicEnrollmentController {

    private final EnrollmentService enrollment;

    public PublicEnrollmentController(EnrollmentService enrollment) {
        this.enrollment = enrollment;
    }

    @GetMapping("/api/v1/public/enroll/{slug}")
    public EnrollmentService.PublicProgram program(@PathVariable String slug) {
        return enrollment.publicProgram(slug);
    }

    @PostMapping("/api/v1/public/enroll/{slug}")
    @ResponseStatus(HttpStatus.CREATED)
    public EnrollmentService.EnrollResult enroll(@PathVariable String slug, @RequestBody EnrollRequest request) {
        return enrollment.enroll(slug, request.firstName(), request.email(), request.phone(), request.marketingConsent());
    }

    public record EnrollRequest(@Size(max = 120) String firstName, @Size(max = 320) String email, @Size(max = 40) String phone, boolean marketingConsent) {}
}
