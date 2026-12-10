# Study Service Backlog (one sprint, 3 weeks)

How to use this file:
- Work top to bottom. Tickets are ordered by dependency.
- Do one task at a time. Each task is meant to take 15 to 60 minutes.
- A ticket is done when every task is ticked and its "Done when" line is true.
- Aim for 1 to 2 tickets per working day. Stop when you hit the daily target, even if you feel like continuing.
- Size: S = under 1 hour, M = 1 to 3 hours, L = half a day or more.

---

## Week 1: Finish the submit-review flow

### ST-01 Clean up obsolete exceptions (S) START HERE, 20 minutes
- [ ] Delete `SessionNotFoundException` and `CardNotFoundException`
- [ ] Delete their two handlers in `GlobalControllerAdvice`
- [ ] Change `HEADER_VALIDATION` text: it says "numeric MySQL ID", which is wrong for this service
- [ ] Build the project
Done when: the project compiles and no 503 handlers remain for missing session or card.

### ST-02 Duplicate-review check (S)
- [ ] In `ReviewRepository`, add a derived `existsBy` method on `sessionId` and `cardId`
- [ ] In `reviewCard`, remove the unused `findAllBySessionId` call and use the new method
- [ ] Throw `CardAlreadyReviewedException` when it returns true (after the "card belongs to session" check)
- [ ] Add a unique compound index on `sessionId` + `cardId` in `ReviewsEntity`
Done when: the same card reviewed twice in one session returns 409.

### ST-03 Decide the SM-2 variant (S)
- [ ] Compare `study-service-flows.md` flow 4 with `Sm2Calculator`
- [ ] Choose: follow the flow doc (no `repetition`) or keep the classic version (with `repetition`)
- [ ] Write the decision in 3 lines at the top of `Sm2Calculator`
- [ ] List what changes in `DueCard`, `Sm2Result` and the PATCH payload
Done when: one variant is chosen and the doc and the code no longer contradict each other.

### ST-04 Finish `Sm2Calculator` (M) blocked by ST-03
- [ ] Apply the chosen variant
- [ ] Add `nextReviewDate` to `Sm2Result` (today + new interval)
- [ ] Make `calculateEaseFactor` private
- [ ] Reject a quality outside 0 to 5 with `IllegalArgumentException`, as flow 4 says
Done when: the class compiles and returns all values the PATCH needs.

### ST-05 Unit tests for `Sm2Calculator` (M) blocked by ST-04
- [ ] New card, quality 4
- [ ] Second pass, quality 5
- [ ] Third pass, quality 3, interval multiplied by ease factor
- [ ] Failure, quality 1, interval back to 1
- [ ] Ease factor never drops below 1.3
- [ ] Out-of-range quality throws
Done when: all tests pass. Compare floats with a delta.

### ST-06 `DeckServiceClient`: read card SM-2 state (M)
- [ ] Decide: study-service fetches state from deck-card-service (recommended) or client sends it
- [ ] Agree the endpoint and JSON field names with deck-card-service. Check the real response in Postman first
- [ ] Add the method to `DeckServiceClient` and the implementation
- [ ] `onStatus`: 404 to `ResourceNotFoundException`, 5xx to `ServiceUnavailableException`
- [ ] Log the parsed object once and check no field is null
Done when: you get a real card state back from a running deck-card-service.

### ST-07 `DeckServiceClient`: PATCH `/internal/cards/{cardId}/sm2` (M) blocked by ST-04
- [ ] Create the request DTO (interval, ease factor, next review date, plus `repetition` if kept)
- [ ] Add the method and implementation with `patch()` and `onStatus` handling
- [ ] Check deck-card-service accepts the payload
Done when: a PATCH changes the card in deck-card-service.

### ST-08 Extend `ReviewsEntity` with before and after state (S)
- [ ] Add previous interval and previous ease factor
- [ ] Add `nextReviewDate`
- [ ] Confirm field names match what `reviewCard` will set
Done when: the entity can store the full before/after SM-2 state, as flow 2 requires.

### ST-09 Wire up `reviewCard` (L) blocked by ST-02, ST-04, ST-06, ST-07, ST-08
- [ ] Inject `Sm2Calculator` and `DeckServiceClient`
- [ ] After the checks: fetch current card state
- [ ] Call the calculator
- [ ] PATCH the new state to deck-card-service
- [ ] Build `ReviewsEntity` (generate `reviewId`, set `reviewedAt`) and save
Done when: submitting a review in Postman saves a review document and updates the card.

### ST-10 Reshape `ReviewResponse` and status code (S) blocked by ST-09
- [ ] Decide what the client needs back (next interval, next review date)
- [ ] Replace the copy of `SessionResponse` fields
- [ ] Return 201 from the controller
Done when: the response contains the review result and the status is 201.

---

## Week 2: Session lifecycle, read endpoints, resilience

### ST-11 Complete the session when all cards are reviewed (M) blocked by ST-09
- [ ] After saving a review, count the session's reviews
- [ ] If the count equals `totalCards`: set status COMPLETED and `completedAt`
- [ ] Compute `avgQualityRating` from the reviews
- [ ] Save the session
Done when: reviewing the last card completes the session, and a further review returns 409.

### ST-12 `GET /sessions/{sessionId}` (S)
- [ ] Controller method with `X-User-Id` header
- [ ] Service: 404 if missing, 403 if not the owner
- [ ] Response DTO: status, startedAt, completedAt, totalCards, avgQualityRating
Done when: it matches flow 3.

### ST-13 `GET /sessions/{sessionId}/reviews` (S)
- [ ] Same session ownership checks as ST-12
- [ ] Use `findAllBySessionId`
- [ ] Map to a response DTO
Done when: it returns every review for the session.

### ST-14 Align "start session" with flow 1 (S)
- [ ] No due cards: return 200 with an empty list, not 404
- [ ] Return 201 on session creation
- [ ] Move the card limit 50 into `ApplicationConstant`
Done when: behaviour matches flow 1.

### ST-15 Confirm `getDueCards` implementation (S)
- [ ] Check the method no longer returns a stub empty list
- [ ] Check the `limit` query parameter is sent
- [ ] Add `onStatus` handling like `getDeckOwner`
Done when: a real call returns cards for a real deck.

### ST-16 Handle WebClient failures (M)
- [ ] Catch connection errors (`WebClientRequestException`) and map to 503
- [ ] Set connect and response timeouts on the WebClient
- [ ] Test by stopping deck-card-service
Done when: a stopped dependency gives 503, not a generic 500.

### ST-17 Error handling polish (S)
- [ ] `NoResourceFoundException` returns 404 and is not logged as ERROR
- [ ] Malformed JSON body returns 400
- [ ] Missing `X-User-Id` header returns 400
Done when: each of the three returns the right status.

### ST-18 End-to-end manual test (M) blocked by ST-11, ST-12, ST-13
- [ ] Postman collection: start session, review all cards, get session, get reviews
- [ ] Save the collection in the repo
Done when: the whole flow runs against a live deck-card-service.

---

## Week 3: Quality, deployment, documentation

### ST-19 Service-layer unit tests (L)
- [ ] `ReviewServiceImpl`: each check throws the right exception (mock repositories)
- [ ] `ReviewServiceImpl`: happy path
- [ ] `StudyServiceImpl`: owner mismatch, no cards, happy path
Done when: coverage reaches the gate in your pipeline (README says 80%).

### ST-20 Integration test with Testcontainers Mongo (M) stretch
- [ ] Add Testcontainers dependency
- [ ] Test repositories and the duplicate-review index
Done when: the test runs in `mvn test` and in CI.

### ST-21 Fix Docker and docker-compose (S)
- [ ] Port mapping: the app listens on 8082, compose maps 8080
- [ ] Use `MONGODB_URI` (what `application.yml` reads) in compose
- [ ] Remove the leftover `container_name` mismatch
- [ ] Run the stack with `docker compose up`
Done when: the service answers on its port from the compose stack.

### ST-22 Configuration for Kubernetes and DocumentDB (M)
- [ ] Confirm `.env` is git-ignored and not committed
- [ ] All secrets come from env vars, none in the repo
- [ ] Document the DocumentDB connection options (TLS) for the `study-db` URI
- [ ] Deck-card-service URL comes from config (already done: `fc.deck-service.base.url`)
Done when: a clean checkout has no credentials in it.

### ST-23 CI and deploy workflow check (M)
- [ ] Read `maven.yml` and `deploy.yml`
- [ ] Confirm the image name is `fc/study-service`
- [ ] Run the pipeline and fix failures
Done when: the pipeline is green on main.

### ST-24 Documentation update (S)
- [ ] README: replace Feign with WebClient
- [ ] Update flows to match the final behaviour
- [ ] Add how to run locally
Done when: the docs match the code.

### ST-25 Kafka events (L) stretch, only if time remains
- [ ] Add the dependency
- [ ] Define payloads for `study.session.completed` and `card.reviewed`
- [ ] Publish on session completion
- [ ] Retry with backoff, log failures, count failures in a metric
Done when: events appear on the topics when a session completes.
