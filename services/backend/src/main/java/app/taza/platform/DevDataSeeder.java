package app.taza.platform;

import app.taza.auth.AuthService;
import app.taza.common.Tokens;
import app.taza.domain.BusinessEntity;
import app.taza.domain.BusinessLocationEntity;
import app.taza.domain.CustomerEntity;
import app.taza.domain.Enums.AccountStatus;
import app.taza.domain.Enums.BillingInterval;
import app.taza.domain.Enums.BusinessStatus;
import app.taza.domain.Enums.CardStatus;
import app.taza.domain.Enums.LocationStatus;
import app.taza.domain.Enums.MembershipRole;
import app.taza.domain.Enums.MembershipStatus;
import app.taza.domain.Enums.PlatformRole;
import app.taza.domain.Enums.ProgramStatus;
import app.taza.domain.Enums.ProgramType;
import app.taza.domain.Enums.ResetBehavior;
import app.taza.domain.Enums.SubscriptionStatus;
import app.taza.domain.Enums.TransactionType;
import app.taza.domain.LoyaltyCardEntity;
import app.taza.domain.LoyaltyProgramEntity;
import app.taza.domain.LoyaltyTransactionEntity;
import app.taza.domain.MembershipEntity;
import app.taza.domain.SubscriptionEntity;
import app.taza.domain.SubscriptionPlanEntity;
import app.taza.domain.UserEntity;
import app.taza.repo.BusinessRepository;
import app.taza.repo.CustomerRepository;
import app.taza.repo.LocationRepository;
import app.taza.repo.LoyaltyCardRepository;
import app.taza.repo.LoyaltyProgramRepository;
import app.taza.repo.LoyaltyTransactionRepository;
import app.taza.repo.MembershipRepository;
import app.taza.repo.SubscriptionPlanRepository;
import app.taza.repo.SubscriptionRepository;
import app.taza.repo.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("dev")
public class DevDataSeeder implements CommandLineRunner {

    public static final String DEV_PASSWORD = "TazaDev123!";
    public static final String DEMO_CODE = "CROCANTEDEMOCARD01";

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final UserRepository users;
    private final BusinessRepository businesses;
    private final MembershipRepository memberships;
    private final LocationRepository locations;
    private final LoyaltyProgramRepository programs;
    private final SubscriptionPlanRepository plans;
    private final SubscriptionRepository subscriptions;
    private final CustomerRepository customers;
    private final LoyaltyCardRepository cards;
    private final LoyaltyTransactionRepository transactions;
    private final PasswordEncoder passwordEncoder;

    public DevDataSeeder(
            UserRepository users,
            BusinessRepository businesses,
            MembershipRepository memberships,
            LocationRepository locations,
            LoyaltyProgramRepository programs,
            SubscriptionPlanRepository plans,
            SubscriptionRepository subscriptions,
            CustomerRepository customers,
            LoyaltyCardRepository cards,
            LoyaltyTransactionRepository transactions,
            PasswordEncoder passwordEncoder) {
        this.users = users;
        this.businesses = businesses;
        this.memberships = memberships;
        this.locations = locations;
        this.programs = programs;
        this.plans = plans;
        this.subscriptions = subscriptions;
        this.customers = customers;
        this.cards = cards;
        this.transactions = transactions;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (users.findByEmailIgnoreCase("admin@taza.dev").isEmpty()) {
            UserEntity admin = user("admin@taza.dev", "TAZA Admin");
            admin.setPlatformRole(PlatformRole.PLATFORM_ADMIN);
            users.save(admin);
        }
        if (businesses.findBySlug("crocante").isPresent()) {
            return;
        }
        UserEntity owner = user("owner@crocante.dev", "Crocante Owner");
        UserEntity staff = user("staff@crocante.dev", "Crocante Staff");
        BusinessEntity business = new BusinessEntity();
        business.setName("Crocante");
        business.setSlug("crocante");
        business.setTimezone("Europe/Berlin");
        business.setCurrency("EUR");
        business.setCountry("DE");
        business.setStatus(BusinessStatus.ACTIVE);
        business.setBillingEmail(owner.getEmail());
        businesses.save(business);
        membership(business, owner, MembershipRole.BUSINESS_OWNER);
        membership(business, staff, MembershipRole.EMPLOYEE);
        BusinessLocationEntity location = new BusinessLocationEntity();
        location.setBusinessId(business.getId());
        location.setName("Main");
        location.setCity("Berlin");
        location.setCountry("DE");
        location.setTimezone(business.getTimezone());
        location.setStatus(LocationStatus.ACTIVE);
        locations.save(location);
        LoyaltyProgramEntity program = new LoyaltyProgramEntity();
        program.setBusinessId(business.getId());
        program.setLocationId(location.getId());
        program.setName("Lunch Club");
        program.setPublicSlug("crocante-lunch");
        program.setDescription("Ten qualifying days unlock one free lunch menu.");
        program.setTerms("Minimum purchase EUR 5. Maximum one stamp per local calendar day. The reward includes a drink and dessert and can be redeemed once.");
        program.setProgramType(ProgramType.STAMPS);
        program.setStatus(ProgramStatus.ACTIVE);
        program.setRewardName("Free lunch menu");
        program.setRewardDescription("Includes a drink and dessert.");
        program.setStampsRequired(10);
        program.setMinPurchaseAmountMinor(500);
        program.setCurrency("EUR");
        program.setMaxStampsPerDay(1);
        program.setRewardExpiresDays(90);
        program.setResetBehavior(ResetBehavior.ROLLOVER);
        program.setWelcomeStamps(0);
        program.setDesignJson(AuthService.defaultDesign());
        programs.save(program);
        SubscriptionPlanEntity plan = plans.findByCode("PRO").orElseThrow();
        SubscriptionEntity subscription = new SubscriptionEntity();
        subscription.setBusinessId(business.getId());
        subscription.setPlanId(plan.getId());
        subscription.setStatus(SubscriptionStatus.TRIALING);
        subscription.setBillingInterval(BillingInterval.MONTHLY);
        subscription.setTrialStartedAt(Instant.now());
        subscription.setTrialEnd(Instant.now().plus(14, ChronoUnit.DAYS));
        subscriptions.save(subscription);
        CustomerEntity customer = new CustomerEntity();
        customer.setBusinessId(business.getId());
        customer.setFirstName("Alex");
        customer.setPublicCode(DEMO_CODE);
        customer.setEnrolledAt(Instant.now().minus(5, ChronoUnit.DAYS));
        customers.save(customer);
        LoyaltyCardEntity card = new LoyaltyCardEntity();
        card.setBusinessId(business.getId());
        card.setCustomerId(customer.getId());
        card.setProgramId(program.getId());
        card.setStampBalance(3);
        card.setLifetimeStamps(3);
        card.setStatus(CardStatus.ACTIVE);
        cards.save(card);
        for (int day = 3; day >= 1; day--) {
            LoyaltyTransactionEntity row = new LoyaltyTransactionEntity();
            row.setBusinessId(business.getId());
            row.setCardId(card.getId());
            row.setTransactionType(TransactionType.STAMP_EARNED);
            row.setStampsDelta(1);
            row.setStampBalanceAfter(4 - day);
            row.setIdempotencyKey("seed-" + day + "-" + Tokens.randomUrlToken());
            row.setNote("Seeded qualifying visit");
            row.setCreatedAt(Instant.now().minus(day, ChronoUnit.DAYS));
            transactions.save(row);
        }
        log.info("Dev seed ready. owner@crocante.dev / {} demo code {}", DEV_PASSWORD, DEMO_CODE);
    }

    private UserEntity user(String email, String name) {
        UserEntity user = new UserEntity();
        user.setEmail(email);
        user.setFullName(name);
        user.setPasswordHash(passwordEncoder.encode(DEV_PASSWORD));
        user.setStatus(AccountStatus.ACTIVE);
        return users.save(user);
    }

    private void membership(BusinessEntity business, UserEntity user, MembershipRole role) {
        MembershipEntity membership = new MembershipEntity();
        membership.setBusinessId(business.getId());
        membership.setUserId(user.getId());
        membership.setRole(role);
        membership.setStatus(MembershipStatus.ACTIVE);
        memberships.save(membership);
    }
}
