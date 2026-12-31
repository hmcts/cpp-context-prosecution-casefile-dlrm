package uk.gov.moj.cpp.pcfdlrm.helper;

import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.findAll;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static com.jayway.jsonpath.matchers.JsonPathMatchers.withJsonPath;
import static java.util.UUID.randomUUID;
import static java.util.stream.Collectors.toMap;
import static uk.gov.justice.services.messaging.JsonObjects.createArrayBuilder;
import static uk.gov.justice.services.messaging.JsonObjects.createObjectBuilder;
import static uk.gov.justice.services.messaging.JsonObjects.createReader;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.core.AllOf.allOf;
import static org.hamcrest.core.Is.is;
import static uk.gov.justice.services.integrationtest.utils.jms.JmsMessageConsumerClientProvider.newPrivateJmsMessageConsumerClientProvider;
import static uk.gov.justice.services.test.utils.core.matchers.JsonEnvelopeMatcher.jsonEnvelope;
import static uk.gov.justice.services.test.utils.core.matchers.JsonEnvelopeMetadataMatcher.metadata;
import static uk.gov.justice.services.test.utils.core.matchers.JsonEnvelopePayloadMatcher.payload;
import static uk.gov.moj.cpp.pcfdlrm.helper.AddMaterialHelper.UPLOAD_FILE_URL;
import static uk.gov.moj.cpp.pcfdlrm.helper.EventSelector.MATERIAL_ADDED_EVENT;
import static uk.gov.moj.cpp.pcfdlrm.helper.EventSelector.MATERIAL_READY_FOR_COURT_DOCUMENT;
import static uk.gov.moj.cpp.pcfdlrm.helper.EventSelector.MIGRATED_CASE_FILE_PROCESSED;
import static uk.gov.moj.cpp.pcfdlrm.helper.EventSelector.MIGRATED_CASE_FILE_RECEIVED;
import static uk.gov.moj.cpp.pcfdlrm.helper.EventSelector.MIGRATED_CASE_NOT_FOUND_IN_AUTOMATION;
import static uk.gov.moj.cpp.pcfdlrm.helper.EventSelector.MIGRATED_CASE_VALIDATED_CREATION_PENDING;
import static uk.gov.moj.cpp.pcfdlrm.stub.ProgressionStub.ADD_COURT_DOCUMENT_COMMAND;
import static uk.gov.moj.cpp.pcfdlrm.test.FixtureLoader.fixture;
import static uk.gov.moj.cpp.pcfdlrm.test.WholePayloadMatcher.matchesWholePayload;

import uk.gov.justice.services.integrationtest.utils.jms.JmsMessageConsumerClient;
import uk.gov.justice.services.messaging.DefaultJsonObjectEnvelopeConverter;
import uk.gov.justice.services.messaging.JsonEnvelope;
import uk.gov.justice.services.messaging.Metadata;

import java.io.StringReader;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import jakarta.json.JsonObject;
import jakarta.json.JsonReader;

import com.github.tomakehurst.wiremock.verification.LoggedRequest;

public class ReceiveMigratedCaseFileHelper extends AbstractTestHelper {

    private static final String PROGRESSION_INITIATE_COURT_PROCEEDINGS = "progression.initiate-court-proceedings";
    private static final String PROSECUTION_CASE_CREATED_PUBLIC_EVENT = "public.progression.prosecution-case-created";
    private static final String INITIATE_COURT_PROCEEDINGS_FIXTURE_DIR = "json/xhibit/initiate-court-proceedings/";
    // Only excludes defendants[0] — every scenario using these fixtures has exactly one defendant.
    // Reusing this helper for a multi-defendant case needs the exclusion list extended per defendant index.
    private static final List<String> INITIATE_COURT_PROCEEDINGS_EXCLUSIONS = List.of(
            "initiateCourtProceedings.prosecutionCases[0].id",
            "initiateCourtProceedings.prosecutionCases[0].prosecutionCaseIdentifier.caseURN",
            "initiateCourtProceedings.prosecutionCases[0].defendants[0].id",
            "initiateCourtProceedings.prosecutionCases[0].defendants[0].masterDefendantId",
            "initiateCourtProceedings.prosecutionCases[0].defendants[0].prosecutionCaseId",
            "initiateCourtProceedings.prosecutionCases[0].defendants[0].courtProceedingsInitiated"
    );
    private final JmsMessageConsumerClient materialAddedEventProcessConsumer = newPrivateJmsMessageConsumerClientProvider(CONTEXT_NAME).withEventNames(MATERIAL_ADDED_EVENT).getMessageConsumerClient();
    private final JmsMessageConsumerClient migratedCaseValidatedCreationPendingConsumer = newPrivateJmsMessageConsumerClientProvider(CONTEXT_NAME).withEventNames(MIGRATED_CASE_VALIDATED_CREATION_PENDING).getMessageConsumerClient();
    private final JmsMessageConsumerClient migratedCaseFileProcessedConsumer = newPrivateJmsMessageConsumerClientProvider(CONTEXT_NAME).withEventNames(MIGRATED_CASE_FILE_PROCESSED).getMessageConsumerClient();
    private final JmsMessageConsumerClient migratedCaseFileReceivedConsumer = newPrivateJmsMessageConsumerClientProvider(CONTEXT_NAME).withEventNames(MIGRATED_CASE_FILE_RECEIVED).getMessageConsumerClient();
    private final JmsMessageConsumerClient migratedCaseNotFoundInAutomationConsumer = newPrivateJmsMessageConsumerClientProvider(CONTEXT_NAME).withEventNames(MIGRATED_CASE_NOT_FOUND_IN_AUTOMATION).getMessageConsumerClient();
    private final JmsMessageConsumerClient materialReadyForCourtDocumentConsumer = newPrivateJmsMessageConsumerClientProvider(CONTEXT_NAME).withEventNames(MATERIAL_READY_FOR_COURT_DOCUMENT).getMessageConsumerClient();

    public void receiveMigratedCaseFile(final String payload) {
        makePostCall(getWriteUrl("/receive-migrated-case-file"),
                "application/vnd.pcfdlrm.receive-migrated-case-file+json",
                payload);
    }

    // accept-migrated-case has no REST resource, so it's triggered the way it is in production: via ProgressionPublicEventProcessor reacting to this public event.
    public void triggerAcceptMigratedCase(final String caseId) {
        final Metadata metadata = JsonEnvelope.metadataBuilder()
                .withId(randomUUID())
                .withName(PROSECUTION_CASE_CREATED_PUBLIC_EVENT)
                .build();

        final JsonObject payload = createObjectBuilder()
                .add("prosecutionCase", createObjectBuilder()
                        .add("id", caseId)
                        .add("defendants", createArrayBuilder())
                        .add("migrationSourceSystem", createObjectBuilder()
                                .add("migrationSourceSystemName", "LIBRA")
                                .add("migrationSourceSystemCaseIdentifier", caseId)))
                .build();

        sendMessage(PROSECUTION_CASE_CREATED_PUBLIC_EVENT, JsonEnvelope.envelopeFrom(metadata, payload));
    }

    public void verifyMigratedCaseAccepted(final AddMaterialHelper addMaterialHelper, final String submissionId, final String caseId, final String caseUrn) {
        await()
                .untilAsserted(() -> {
                    final JsonEnvelope event = addMaterialHelper.verifyInMessagingQueue(migratedCaseFileProcessedConsumer);

                    assertThat(event, jsonEnvelope(metadata().withName(MIGRATED_CASE_FILE_PROCESSED), payload().isJson(allOf(
                            withJsonPath("submissionId", is(submissionId)),
                            withJsonPath("caseId", is(caseId)),
                            withJsonPath("caseUrn", is(caseUrn)),
                            withJsonPath("processingIsSuccessful", is(true))
                    ))));
                });
    }

    public void verifyMigratedCaseFileReceived(final AddMaterialHelper addMaterialHelper, final String submissionId) {
        await()
                .atMost(30, TimeUnit.SECONDS)
                .untilAsserted(() -> {
                    final JsonEnvelope event = addMaterialHelper.verifyInMessagingQueue(migratedCaseFileReceivedConsumer);
                    assertThat(event, jsonEnvelope(metadata().withName(MIGRATED_CASE_FILE_RECEIVED), payload().isJson(
                            withJsonPath("receiveMigratedCaseFile.submissionId", is(submissionId))
                    )));
                });
    }

    public JsonEnvelope nextMaterialAdded(final AddMaterialHelper addMaterialHelper) {
        return addMaterialHelper.verifyInMessagingQueue(materialAddedEventProcessConsumer);
    }

    public JsonEnvelope nextMaterialReadyForCourtDocument(final AddMaterialHelper addMaterialHelper) {
        return addMaterialHelper.verifyInMessagingQueue(materialReadyForCourtDocumentConsumer);
    }

    public void verifyMigratedCaseNotFoundInAutomation(final AddMaterialHelper addMaterialHelper) {
        await()
                .untilAsserted(() -> {
                    final JsonEnvelope event = addMaterialHelper.verifyInMessagingQueue(migratedCaseNotFoundInAutomationConsumer);

                    assertThat(event, jsonEnvelope(metadata().withName(MIGRATED_CASE_NOT_FOUND_IN_AUTOMATION), payload().isJson(
                            withJsonPath("description", is("Migrated case not found in Automation"))
                    )));
                });
    }

    public void verifyCaseProcessed(AddMaterialHelper addMaterialHelper, String submissionId, String description) {
        await()
                .untilAsserted(() -> {
                    final JsonEnvelope materialAddedEnvelop = addMaterialHelper.verifyInMessagingQueue(migratedCaseFileProcessedConsumer);

                    assertThat(materialAddedEnvelop, jsonEnvelope(metadata().withName(MIGRATED_CASE_FILE_PROCESSED), payload().isJson(allOf(
                            withJsonPath("description", is(description)),
                            withJsonPath("submissionId", is(submissionId))
                    ))));
                });
    }

    public void verifyReceiveMigratedCaseFileForSingleMaterial(AddMaterialHelper addMaterialHelper, String submissionId, String[] filepathIndexOne, final String fileType) {

        await()
                .untilAsserted(() -> {
                    final JsonEnvelope materialAddedEnvelop = addMaterialHelper.verifyInMessagingQueue(materialAddedEventProcessConsumer);

                    assertThat(materialAddedEnvelop, jsonEnvelope(metadata().withName(MATERIAL_ADDED_EVENT), payload().isJson(allOf(
                            withJsonPath("material.fileCloudLocation", is("http://inazure/secrets/" + filepathIndexOne[0])),
                            withJsonPath("material.fileType", is(fileType))
                    ))));
                });

        addMaterialHelper.verifyUploadMaterialCalled("http://inazure/secrets/" + filepathIndexOne[0]);

        await()
                .atMost(5, TimeUnit.SECONDS)
                .untilAsserted(() -> {
                    final JsonEnvelope migratedCaseValidatedCreationPendingEvent = addMaterialHelper.verifyInMessagingQueue(migratedCaseValidatedCreationPendingConsumer);
                    assertThat(migratedCaseValidatedCreationPendingEvent, jsonEnvelope(metadata().withName(MIGRATED_CASE_VALIDATED_CREATION_PENDING), payload().isJson(allOf(
                            withJsonPath("receiveMigratedCaseFile.submissionId", is(submissionId))
                    ))));
                });
    }

    public void verifyReceiveMigratedCaseFileForMultipleMaterial(AddMaterialHelper addMaterialHelper, String submissionId, String[] filepathIndexOne, final String fileType) {
        verifyReceiveMigratedCaseFileForMultipleMaterial(addMaterialHelper, submissionId, filepathIndexOne, fileType, null);
    }

    public void verifyReceiveMigratedCaseFileForMultipleMaterial(AddMaterialHelper addMaterialHelper, String submissionId, String[] filepathIndexOne, final String fileType, final String expectedDefaultedHearingTime) {

        await()
                .untilAsserted(() -> {
                    final JsonEnvelope materialAddedEnvelop = addMaterialHelper.verifyInMessagingQueue(materialAddedEventProcessConsumer);

                    assertThat(materialAddedEnvelop, jsonEnvelope(metadata().withName(MATERIAL_ADDED_EVENT), payload().isJson(allOf(
                            withJsonPath("material.fileCloudLocation", is("http://inazure/secrets/" + filepathIndexOne[0])),
                            withJsonPath("material.fileType", is(fileType))
                    ))));
                });

        if(filepathIndexOne.length > 1 ){
            await()
                    .untilAsserted(() -> {
                        final JsonEnvelope secondMaterialAddedEnvelop = addMaterialHelper.verifyInMessagingQueue(materialAddedEventProcessConsumer);

                        assertThat(secondMaterialAddedEnvelop, jsonEnvelope(metadata().withName(MATERIAL_ADDED_EVENT), payload().isJson(allOf(
                                withJsonPath("material.fileCloudLocation", is("http://inazure/secrets/" + filepathIndexOne[1])),
                                withJsonPath("material.fileType", is(fileType))
                        ))));
                    });

            addMaterialHelper.verifyUploadMaterialCalled("http://inazure/secrets/" + filepathIndexOne[1]);
        }

        await()
                .atMost(5, TimeUnit.SECONDS)
                .untilAsserted(() -> {
                    final JsonEnvelope migratedCaseValidatedCreationPendingEvent = addMaterialHelper.verifyInMessagingQueue(migratedCaseValidatedCreationPendingConsumer);
                    if (expectedDefaultedHearingTime != null) {
                        assertThat(migratedCaseValidatedCreationPendingEvent, jsonEnvelope(metadata().withName(MIGRATED_CASE_VALIDATED_CREATION_PENDING), payload().isJson(allOf(
                                withJsonPath("receiveMigratedCaseFile.submissionId", is(submissionId)),
                                withJsonPath("migratedHearingWithReferenceDataList[0].migratedHearing.timeOfHearing", is(expectedDefaultedHearingTime))
                        ))));
                    } else {
                        assertThat(migratedCaseValidatedCreationPendingEvent, jsonEnvelope(metadata().withName(MIGRATED_CASE_VALIDATED_CREATION_PENDING), payload().isJson(allOf(
                                withJsonPath("receiveMigratedCaseFile.submissionId", is(submissionId))
                        ))));
                    }
                });
    }

    public void verifyCourtProceedingsForCaseCreationHasBeenInitiated(final String containedString, final String fixtureName) {

        await()
                .atMost(30, TimeUnit.SECONDS)
                .untilAsserted(() ->
                        assertThat(findAll(postRequestedFor(urlMatching("/progression-service/command/api/rest/progression/initiatecourtproceedings"))
                                .withRequestBody(containing(containedString))).size(), is(1)));

        try (final JsonReader jsonReader = createReader(new StringReader(getLastLoggedRequest(containedString)))) {

            final JsonObject jsonObject = jsonReader.readObject();

            final DefaultJsonObjectEnvelopeConverter defaultJsonObjectEnvelopeConverter = new DefaultJsonObjectEnvelopeConverter();

            final JsonEnvelope envelope = defaultJsonObjectEnvelopeConverter.asEnvelope(jsonObject);

            assertThat(envelope.metadata().name(), is(PROGRESSION_INITIATE_COURT_PROCEEDINGS));

            assertThat(envelope.payloadAsJsonObject().toString(),
                    matchesWholePayload(fixture(INITIATE_COURT_PROCEEDINGS_FIXTURE_DIR + fixtureName + ".json"), INITIATE_COURT_PROCEEDINGS_EXCLUSIONS));
        }
    }

    public void verifyCourtProceedingsForCaseCreationHasBeenInitiatedWithAllocationDecision(final String containedString, final String fixtureName) {

        await()
                .atMost(30, TimeUnit.SECONDS)
                .untilAsserted(() ->
                        assertThat(findAll(postRequestedFor(urlMatching("/progression-service/command/api/rest/progression/initiatecourtproceedings"))
                                .withRequestBody(containing(containedString))).size(), is(1)));

        try (final JsonReader jsonReader = createReader(new StringReader(getLastLoggedRequest(containedString)))) {

            final JsonObject jsonObject = jsonReader.readObject();

            final DefaultJsonObjectEnvelopeConverter defaultJsonObjectEnvelopeConverter = new DefaultJsonObjectEnvelopeConverter();

            final JsonEnvelope envelope = defaultJsonObjectEnvelopeConverter.asEnvelope(jsonObject);

            assertThat(envelope.metadata().name(), is(PROGRESSION_INITIATE_COURT_PROCEEDINGS));

            assertThat(envelope.payloadAsJsonObject().toString(),
                    matchesWholePayload(fixture(INITIATE_COURT_PROCEEDINGS_FIXTURE_DIR + fixtureName + ".json"), INITIATE_COURT_PROCEEDINGS_EXCLUSIONS));
        }
    }

    public void verifyMigratedCaseFileReceivedWithDefaultedHearingTime(final AddMaterialHelper addMaterialHelper, final String expectedDefaultedUtcTime) {
        await()
                .atMost(30, TimeUnit.SECONDS)
                .untilAsserted(() -> {
                    final JsonEnvelope event = addMaterialHelper.verifyInMessagingQueue(migratedCaseFileReceivedConsumer);
                    assertThat(event, jsonEnvelope(metadata().withName(MIGRATED_CASE_FILE_RECEIVED), payload().isJson(allOf(
                            withJsonPath("receiveMigratedCaseFile.migratedCaseDetails.hearings", hasSize(5)),
                            withJsonPath("receiveMigratedCaseFile.migratedCaseDetails.hearings[0].timeOfHearing", is(expectedDefaultedUtcTime)),
                            withJsonPath("receiveMigratedCaseFile.migratedCaseDetails.hearings[1].timeOfHearing", is("10:05:00")),
                            withJsonPath("receiveMigratedCaseFile.migratedCaseDetails.hearings[2].timeOfHearing", is("08:30:00")),
                            withJsonPath("receiveMigratedCaseFile.migratedCaseDetails.hearings[3].timeOfHearing", is(expectedDefaultedUtcTime)),
                            withJsonPath("receiveMigratedCaseFile.migratedCaseDetails.hearings[4].timeOfHearing", is("09:30:00"))
                    ))));
                });
    }

    public void verifyCourtProceedingsInitiatedWithoutOffenceCustodyTimeLimit(final String caseUrn, final String offenceId) {

        await()
                .atMost(30, TimeUnit.SECONDS)
                .untilAsserted(() ->
                        assertThat(findAll(postRequestedFor(urlMatching("/progression-service/command/api/rest/progression/initiatecourtproceedings"))
                                .withRequestBody(containing(caseUrn))).size(), is(1)));

        final String requestBody = getLastLoggedRequest(caseUrn);

        assertThat(requestBody, containsString(offenceId));
        assertThat(requestBody, not(containsString("custodyTimeLimit")));
    }

    // Progression's add-court-document takes the materialId as a path parameter; the body is the payload without it.
    public Map<String, JsonObject> addCourtDocumentRequestsByMaterialIdFor(final String caseId, final int expectedRequests) {
        await()
                .atMost(30, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(findAddCourtDocumentRequests(caseId).size(), is(expectedRequests)));

        return findAddCourtDocumentRequests(caseId).stream()
                .collect(toMap(
                        loggedRequest -> loggedRequest.getUrl().substring(ADD_COURT_DOCUMENT_COMMAND.length()),
                        loggedRequest -> {
                            try (final JsonReader jsonReader = createReader(new StringReader(loggedRequest.getBodyAsString()))) {
                                return jsonReader.readObject();
                            }
                        }));
    }

    public List<JsonObject> uploadFileRequestsFor(final String fileCloudLocation, final int expectedRequests) {
        await()
                .atMost(30, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(findUploadFileRequests(fileCloudLocation).size(), is(expectedRequests)));

        return findUploadFileRequests(fileCloudLocation).stream()
                .map(loggedRequest -> {
                    try (final JsonReader jsonReader = createReader(new StringReader(loggedRequest.getBodyAsString()))) {
                        return jsonReader.readObject();
                    }
                })
                .toList();
    }

    private static List<LoggedRequest> findUploadFileRequests(final String fileCloudLocation) {
        return findAll(postRequestedFor(urlPathMatching(UPLOAD_FILE_URL))
                .withRequestBody(containing(fileCloudLocation)));
    }

    private static List<LoggedRequest> findAddCourtDocumentRequests(final String caseId) {
        return findAll(postRequestedFor(urlPathMatching(ADD_COURT_DOCUMENT_COMMAND + ".+"))
                .withRequestBody(containing(caseId)));
    }

    public static String getLastLoggedRequest(final String caseUrn) {
        final List<LoggedRequest> loggedRequests = findAll(postRequestedFor(urlMatching("/progression-service/command/api/rest/progression/initiatecourtproceedings"))
                .withRequestBody(containing(caseUrn)));

        return loggedRequests.get(loggedRequests.size() - 1).getBodyAsString();
    }

}
