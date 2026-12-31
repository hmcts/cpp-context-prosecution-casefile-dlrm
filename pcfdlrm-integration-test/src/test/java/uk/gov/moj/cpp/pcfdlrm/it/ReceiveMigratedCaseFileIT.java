package uk.gov.moj.cpp.pcfdlrm.it;


import static java.util.UUID.randomUUID;
import static uk.gov.justice.services.messaging.JsonObjects.createObjectBuilder;
import static org.apache.openejb.config.QuickJarsTxtParser.FILE_NAME;
import static uk.gov.justice.services.messaging.Envelope.metadataBuilder;

import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.findAll;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static uk.gov.moj.cpp.pcfdlrm.helper.AddMaterialHelper.PDF_MIME_TYPE;
import static uk.gov.moj.cpp.pcfdlrm.helper.FileUtil.getStringFromResource;
import static uk.gov.moj.cpp.pcfdlrm.helper.WiremockTestHelper.createCommonMockEndpoints;
import static uk.gov.moj.cpp.pcfdlrm.stub.ProgressionStub.stubForAddCourtDocument;
import static uk.gov.moj.cpp.pcfdlrm.stub.ReferenceDataStub.stubGetDocumentsTypeAccess;

import uk.gov.justice.services.messaging.JsonEnvelope;
import uk.gov.justice.services.messaging.JsonObjects;
import uk.gov.justice.services.messaging.Metadata;
import uk.gov.moj.cpp.pcfdlrm.helper.AddMaterialHelper;
import uk.gov.moj.cpp.pcfdlrm.helper.ReceiveMigratedCaseFileHelper;

import java.io.StringReader;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import jakarta.json.JsonArrayBuilder;
import jakarta.json.JsonObject;
import jakarta.json.JsonObjectBuilder;

import org.apache.commons.lang3.RandomStringUtils;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class ReceiveMigratedCaseFileIT {
    private static final String NO_MATCHING_DEFENDANTS_WITH_HEARINGS_FOUND_FOR_HEARING = "No matching defendants with hearings found for the hearing";

    private static final String COURT_RECORD_SHEET_NOT_PDF = "Court Record Sheet must be a PDF file";

    private final ReceiveMigratedCaseFileHelper receiveMigratedCaseFileHelper = new ReceiveMigratedCaseFileHelper();

    private final AddMaterialHelper addMaterialHelper = new AddMaterialHelper();

    // DD-43463: accepted LIBRA bundle codes and their STE reference-data level. DD-44070: 1006-1010. DD-44071: 1001-1005.
    private static final Map<String, String> LIBRA_BUNDLE_LEVELS = Map.ofEntries(
            Map.entry("1", "Defendant level"),
            Map.entry("2", "Defendant level"),
            Map.entry("3", "Case level"),
            Map.entry("6", "Defendant level"),
            Map.entry("8", "Case level"),
            Map.entry("99", "Defendant level"),
            Map.entry("1001", "Case level"),
            Map.entry("1002", "Case level"),
            Map.entry("1003", "Case level"),
            Map.entry("1004", "Case level"),
            Map.entry("1005", "Case level"),
            Map.entry("1006", "Case level"),
            Map.entry("1007", "Case level"),
            Map.entry("1008", "Case level"),
            Map.entry("1009", "Case level"),
            Map.entry("1010", "Case level"));

    // documentTypeId of each accepted LIBRA bundle's section in the reference-data stubs.
    private static final Map<String, String> LIBRA_BUNDLE_DOCUMENT_TYPE_IDS = Map.ofEntries(
            Map.entry("1", "460f6f7a-c002-11e8-a355-529269fb1662"),
            Map.entry("2", "540f6f7a-c002-11e9-a355-529269fb1662"),
            Map.entry("3", "530f6f7a-c002-11e9-a355-529269fb1662"),
            Map.entry("6", "550f6f7a-c002-11e9-a355-529269fb1662"),
            Map.entry("8", "530f6f7a-c002-11e9-a355-529269fb1662"),
            Map.entry("99", "520f6f7a-c002-11e9-a355-529269fb1662"),
            Map.entry("1001", "460f95d6-c002-11e8-a355-529269fb1459"),
            Map.entry("1002", "6b9df1fb-7bce-4e33-88dd-db91f75adeb8"),
            Map.entry("1003", "460faa26-c002-11e8-a355-529269fb1459"),
            Map.entry("1004", "460fa0da-c002-11e8-a355-529269fb1459"),
            Map.entry("1005", "f471eb51-614c-4447-bd8d-28f9c2815c9e"),
            Map.entry("1006", "460f8154-c002-11e8-a355-529269fb1459"),
            Map.entry("1007", "460f851e-c002-11e8-a355-529269fb1459"),
            Map.entry("1008", "530f6f7a-c002-11e9-a355-529269fb1662"),
            Map.entry("1009", "460f8c80-c002-11e8-a355-529269fb1459"),
            Map.entry("1010", "460f937e-c002-11e8-a355-529269fb1459"));

    // documentTypeId of "Private section - Judges & HMCTS" (PSJH) in the reference-data stubs.
    private static final String PRIVATE_SECTION_DOCUMENT_TYPE_ID = "520f6f7a-c002-11e9-a355-529269fb1662";

    @BeforeAll
    static void setup() {
        createCommonMockEndpoints();
        stubWireMocks();
        stubForAddCourtDocument();
    }

    public static Stream<Arguments> data() {
        return Stream.of(
                Arguments.of("command-json/pcfdlrm.command.receive-migrated-case-file.json", new String[]{"1"}, "99"),
                Arguments.of("command-json/pcfdlrm.command.receive-multiple-hearing-migrated-case-file.json", new String[]{"3", "4"}, "9"),
                Arguments.of("command-json/pcfdlrm.command.receive-multiple-hearing-wc-migrated-case-file.json", new String[]{"5", "6"},"9"),
                Arguments.of("command-json/pcfdlrm.command.receive-migrated-case-file-xhibit.json", new String[]{"7"},"99"),
                Arguments.of("command-json/pcfdlrm.command.receive-migrated-case-file-xhibit-custody.json", new String[]{"9"}, "99"),
                Arguments.of("command-json/pcfdlrm.command.receive-multiple-hearing-migrated-complex-case-file.json", new String[]{"17"},"99"),
                Arguments.of("command-json/pcfdlrm.command.receive-migrated-case-file-unrecognised-hearingLanguage.json", new String[]{"18"},"99"),
                Arguments.of("command-json/pcfdlrm.command.receive-migrated-case-file-xhibit-no-sending-court.json", new String[]{"22"},"99")
        );
    }

    @ParameterizedTest
    @MethodSource("data")
    void receiveMigratedCaseFile(final String path, final String[] filePathIndex, String fileType) {
        final String submissionId = UUID.randomUUID().toString();
        final String caseId = UUID.randomUUID().toString();
        final String staticPayLoad = getStringFromResource(path)
                .replace("SUBMISSION_ID", submissionId)
                .replace("CASE_ID", caseId)
                .replace("HEARING_DATE", LocalDate.now().plusDays(1).toString());


        receiveMigratedCaseFileHelper.receiveMigratedCaseFile(staticPayLoad);
        receiveMigratedCaseFileHelper.verifyReceiveMigratedCaseFileForMultipleMaterial(addMaterialHelper, submissionId, filePathIndex, fileType);
    }

    @Test
    void receiveMigratedCaseFileWhenXhibitMaterialIsNotPdf() {
        final String submissionId = UUID.randomUUID().toString();
        final String caseId = UUID.randomUUID().toString();
        final String staticPayLoad = getStringFromResource("command-json/pcfdlrm.command.receive-migrated-case-file-xhibit-invalid-file-type.json")
                .replace("SUBMISSION_ID", submissionId)
                .replace("CASE_ID", caseId)
                .replace("HEARING_DATE", LocalDate.now().plusDays(1).toString());

        receiveMigratedCaseFileHelper.receiveMigratedCaseFile(staticPayLoad);
        receiveMigratedCaseFileHelper.verifyCaseProcessed(addMaterialHelper, submissionId, COURT_RECORD_SHEET_NOT_PDF);
    }

    @Test
    void receiveMigratedCaseFileWhenNoVerdictDate() {
        final String submissionId = UUID.randomUUID().toString();
        final String caseId = UUID.randomUUID().toString();
        final String staticPayLoad = getStringFromResource("command-json/pcfdlrm.command.receive-migrated-case-file-xhibit-no-verdict-date.json")
                .replace("SUBMISSION_ID", submissionId)
                .replace("CASE_ID", caseId)
                .replace("HEARING_DATE", LocalDate.now().plusDays(1).toString());

        receiveMigratedCaseFileHelper.receiveMigratedCaseFile(staticPayLoad);
        receiveMigratedCaseFileHelper.verifyCaseProcessed(addMaterialHelper, submissionId, "Missing or Invalid verdict date");
    }

    @Test
    void receiveMigratedCaseFileWhenSourceSystemIsXHIBITWhenGenderNotInCP() {
        final String submissionId = UUID.randomUUID().toString();
        final String caseId = UUID.randomUUID().toString();
        final String staticPayLoad = getStringFromResource("command-json/pcfdlrm.command.receive-migrated-case-file-xhibit-gender.json")
                .replace("SUBMISSION_ID", submissionId)
                .replace("CASE_ID", caseId);

        final String[] filepathIndexOne = {"11"};
        receiveMigratedCaseFileHelper.receiveMigratedCaseFile(staticPayLoad);
        receiveMigratedCaseFileHelper.verifyReceiveMigratedCaseFileForMultipleMaterial(addMaterialHelper, submissionId, filepathIndexOne, "99");
    }

    @Test
    void receiveMigratedCaseFileWithNotGuiltyPleaAndMissingPleaDate() {
        final String submissionId = UUID.randomUUID().toString();
        final String caseId = UUID.randomUUID().toString();
        final String staticPayLoad = getStringFromResource("command-json/pcfdlrm.command.receive-migrated-case-file-xhibit-with-not-guilty-plea.json")
                .replace("SUBMISSION_ID", submissionId)
                .replace("CASE_ID", caseId)
                .replace("HEARING_DATE", LocalDate.now().plusDays(1).toString());
        final String[] filepathIndexOne = {"13"};
        receiveMigratedCaseFileHelper.receiveMigratedCaseFile(staticPayLoad);
        receiveMigratedCaseFileHelper.verifyReceiveMigratedCaseFileForMultipleMaterial(addMaterialHelper, submissionId, filepathIndexOne, "99");

    }

    @ParameterizedTest
    @CsvSource({"true, 15", "false, 16"})
    void shouldReceiveMigratedCaseFileWithRetrialIndicator(boolean retrialIndicator, String index) {
        final String submissionId = UUID.randomUUID().toString();

        final String caseId = UUID.randomUUID().toString();

        final String defendantId = UUID.randomUUID().toString();

        final String materialId = randomUUID().toString();

        final String caseUrn = RandomStringUtils.secure().nextAlphanumeric(10);

        final String staticPayLoad = getStringFromResource("command-json/pcfdlrm.command.receive-migrated-case-file-retrail-indicator-"+retrialIndicator+".json")
                .replace("SUBMISSION_ID", submissionId)
                .replace("CASE_ID", caseId)
                .replace("CASE_URN", caseUrn)
                .replace("DEFENDANT_ID", defendantId)
                .replace("HEARING_DATE", LocalDate.now().plusDays(1).toString());

        receiveMigratedCaseFileHelper.receiveMigratedCaseFile(staticPayLoad);

        receiveMigratedCaseFileHelper.verifyReceiveMigratedCaseFileForSingleMaterial(addMaterialHelper, submissionId, new String[]{index}, "99");

        final JsonEnvelope materialAddedToMaterialContextPayload = createMaterialAddedPayload(materialId, caseId, defendantId);

        addMaterialHelper.sendMessage(materialAddedToMaterialContextPayload.metadata().name(), materialAddedToMaterialContextPayload);

        receiveMigratedCaseFileHelper.verifyCourtProceedingsForCaseCreationHasBeenInitiated(caseUrn, retrialIndicator ? "retrial-true" : "retrial-false");
    }

    // DD-43888: the LIBRA row reuses the XHIBIT payload with the source system swapped and its own material
    // location, as each upload location must be unique across the run.
    @ParameterizedTest
    @CsvSource({"command-json/pcfdlrm.command.receive-migrated-case-file-with-no-allocation-decision.json, 20, allocation-no-decision, XHIBIT",
                "command-json/pcfdlrm.command.receive-migrated-case-file-with-allocation-decision.json, 21, allocation-with-decision, XHIBIT",
                "command-json/pcfdlrm.command.receive-migrated-case-file-with-indictable-allocation-decision.json, 19, allocation-with-indictable-decision, XHIBIT",
                "command-json/pcfdlrm.command.receive-migrated-case-file-with-allocation-decision.json, 24, libra-allocation-with-decision, LIBRA"
    })
    void shouldSetAllocationDecisionForDifferentScenario(String fileName, String index, String initiateCourtProceedingsFixture, String sourceSystemName) {

        final String submissionId = UUID.randomUUID().toString();

        final String caseId = UUID.randomUUID().toString();

        final String defendantId = UUID.randomUUID().toString();

        final String materialId = randomUUID().toString();

        final String caseUrn = RandomStringUtils.secure().nextAlphanumeric(10);

        final String staticPayLoad = getStringFromResource(fileName)
                .replace("SUBMISSION_ID", submissionId)
                .replace("CASE_ID", caseId)
                .replace("CASE_URN", caseUrn)
                .replace("DEFENDANT_ID", defendantId)
                .replace("HEARING_DATE", LocalDate.now().plusDays(1).toString())
                .replace("\"migrationSourceSystemName\": \"XHIBIT\"", "\"migrationSourceSystemName\": \"" + sourceSystemName + "\"")
                .replaceAll("http://inazure/secrets/\\d+", "http://inazure/secrets/" + index);

        receiveMigratedCaseFileHelper.receiveMigratedCaseFile(staticPayLoad);

        receiveMigratedCaseFileHelper.verifyReceiveMigratedCaseFileForSingleMaterial(addMaterialHelper, submissionId, new String[]{ index }, "99");

        final JsonEnvelope materialAddedToMaterialContextPayload = createMaterialAddedPayload(materialId, caseId, defendantId);

        addMaterialHelper.sendMessage(materialAddedToMaterialContextPayload.metadata().name(), materialAddedToMaterialContextPayload);

        receiveMigratedCaseFileHelper.verifyCourtProceedingsForCaseCreationHasBeenInitiatedWithAllocationDecision(caseUrn, initiateCourtProceedingsFixture);
    }

    // Every accepted LIBRA bundle is matched against reference data and reaches Progression as an
    // add-court-document on accept, with its reference-data document type and level. Reuses the XHIBIT allocation-decision payload with the source system and
    // materials swapped; upload locations 25-30 and 36-45 are not used by any other test (verifyUploadMaterialCalled
    // matches by substring, so "3"/"4" also match 30-45).
    @Test
    void shouldSendEveryAcceptedLibraBundleForCourtDocumentOnAccept() {
        final String submissionId = UUID.randomUUID().toString();
        final String caseId = UUID.randomUUID().toString();
        final String defendantId = UUID.randomUUID().toString();
        final String caseUrn = RandomStringUtils.secure().nextAlphanumeric(10);

        final String staticPayLoad = getStringFromResource("command-json/pcfdlrm.command.receive-migrated-case-file-with-allocation-decision.json")
                .replace("SUBMISSION_ID", submissionId)
                .replace("CASE_ID", caseId)
                .replace("CASE_URN", caseUrn)
                .replace("DEFENDANT_ID", defendantId)
                .replace("HEARING_DATE", LocalDate.now().plusDays(1).toString())
                .replace("\"migrationSourceSystemName\": \"XHIBIT\"", "\"migrationSourceSystemName\": \"LIBRA\"");

        receiveMigratedCaseFileHelper.receiveMigratedCaseFile(withLibraMaterials(staticPayLoad));

        // pcfdlrm sets each material's document type and level from reference data.
        final Map<String, String> materialIdToBundle = new HashMap<>();
        final Map<String, String> bundleToLevel = new HashMap<>();
        final Map<String, String> bundleToDocumentTypeId = new HashMap<>();
        for (int i = 0; i < LIBRA_BUNDLE_LEVELS.size(); i++) {
            final JsonObject materialAdded = receiveMigratedCaseFileHelper.nextMaterialAdded(addMaterialHelper).payloadAsJsonObject();
            final String bundle = materialAdded.getJsonObject("material").getString("fileType");
            final String level = materialAdded.getString("documentCategory");
            final String documentTypeId = materialAdded.getString("documentTypeId");
            bundleToLevel.put(bundle, level);
            bundleToDocumentTypeId.put(bundle, documentTypeId);

            // Material echoes back the ccMetadata pcfdlrm sent it.
            final String materialId = randomUUID().toString();
            materialIdToBundle.put(materialId, bundle);
            sendMaterialAdded(createMaterialAddedPayload(materialId, caseId, defendantId, level, null, documentTypeId));
        }
        assertThat(bundleToLevel, is(LIBRA_BUNDLE_LEVELS));
        assertThat(bundleToDocumentTypeId, is(LIBRA_BUNDLE_DOCUMENT_TYPE_IDS));

        receiveMigratedCaseFileHelper.verifyMigratedCaseFileReceived(addMaterialHelper, submissionId);
        receiveMigratedCaseFileHelper.triggerAcceptMigratedCase(caseId);

        final Map<String, String> materialsNotYetReady = new HashMap<>(materialIdToBundle);
        for (int i = 0; i < LIBRA_BUNDLE_LEVELS.size(); i++) {
            final JsonObject event = receiveMigratedCaseFileHelper.nextMaterialReadyForCourtDocument(addMaterialHelper).payloadAsJsonObject();
            final String bundle = materialsNotYetReady.remove(event.getString("materialId"));
            final JsonObject category = event.getJsonObject("courtDocument").getJsonObject("documentCategory");

            if ("Case level".equals(LIBRA_BUNDLE_LEVELS.get(bundle))) {
                assertThat("bundle " + bundle, category.getJsonObject("caseDocument").getString("prosecutionCaseId"), is(caseId));
                assertThat("bundle " + bundle, category.containsKey("defendantDocument"), is(false));
            } else {
                assertThat("bundle " + bundle, category.getJsonObject("defendantDocument").getJsonArray("defendants").getString(0), is(defendantId));
                assertThat("bundle " + bundle, category.getJsonObject("defendantDocument").getJsonArray("defendants").size(), is(1));
            }
        }
        assertThat(materialsNotYetReady.isEmpty(), is(true));

        final Map<String, JsonObject> addCourtDocumentRequests =
                receiveMigratedCaseFileHelper.addCourtDocumentRequestsByMaterialIdFor(caseId, LIBRA_BUNDLE_LEVELS.size());
        assertThat(addCourtDocumentRequests.keySet(), is(materialIdToBundle.keySet()));
        for (final Map.Entry<String, JsonObject> request : addCourtDocumentRequests.entrySet()) {
            final String materialId = request.getKey();
            final String bundle = materialIdToBundle.get(materialId);
            final JsonObject courtDocument = request.getValue().getJsonObject("courtDocument");
            assertThat("bundle " + bundle, courtDocument.getJsonArray("materials").getJsonObject(0).getString("id"), is(materialId));
            assertThat("bundle " + bundle, courtDocument.getString("documentTypeId"), is(LIBRA_BUNDLE_DOCUMENT_TYPE_IDS.get(bundle)));

            final JsonObject category = courtDocument.getJsonObject("documentCategory");
            if ("Case level".equals(LIBRA_BUNDLE_LEVELS.get(bundle))) {
                assertThat("bundle " + bundle, category.getJsonObject("caseDocument").getString("prosecutionCaseId"), is(caseId));
                assertThat("bundle " + bundle, category.containsKey("defendantDocument"), is(false));
            } else {
                assertThat("bundle " + bundle, category.getJsonObject("defendantDocument").getJsonArray("defendants").getString(0), is(defendantId));
                assertThat("bundle " + bundle, category.getJsonObject("defendantDocument").getJsonArray("defendants").size(), is(1));
            }
        }

        receiveMigratedCaseFileHelper.verifyMigratedCaseAccepted(addMaterialHelper, submissionId, caseId, caseUrn);
    }

    // The LIBRA upload date arrives as the migrated material's receivedDateTime and reaches the court
    // document as materials[0].receivedDateTime. Upload location 31 is unique across the run.
    @Test
    void shouldSendLibraMaterialUploadDateAsCourtDocumentReceivedDateTimeOnAccept() {
        final String submissionId = UUID.randomUUID().toString();
        final String caseId = UUID.randomUUID().toString();
        final String defendantId = UUID.randomUUID().toString();
        final String caseUrn = RandomStringUtils.secure().nextAlphanumeric(10);
        final ZonedDateTime libraUploadDateTime = ZonedDateTime.parse("2019-03-14T10:22:31.107Z");

        final String staticPayLoad = getStringFromResource("command-json/pcfdlrm.command.receive-migrated-case-file-with-allocation-decision.json")
                .replace("SUBMISSION_ID", submissionId)
                .replace("CASE_ID", caseId)
                .replace("CASE_URN", caseUrn)
                .replace("DEFENDANT_ID", defendantId)
                .replace("HEARING_DATE", LocalDate.now().plusDays(1).toString())
                .replace("\"migrationSourceSystemName\": \"XHIBIT\"", "\"migrationSourceSystemName\": \"LIBRA\"");

        final JsonObject receiveMigratedCaseFile = JsonObjects.createReader(new StringReader(staticPayLoad)).readObject();
        receiveMigratedCaseFileHelper.receiveMigratedCaseFile(JsonObjects.createObjectBuilder(receiveMigratedCaseFile)
                .add("materials", JsonObjects.createArrayBuilder().add(createObjectBuilder()
                        .add("id", randomUUID().toString())
                        .add("azureLocation", "http://inazure/secrets/31")
                        .add("fileName", "bundle-3.pdf")
                        .add("fileType", "3")
                        .add("documentType", 2)
                        .add("receivedDateTime", libraUploadDateTime.toOffsetDateTime().toString())))
                .build()
                .toString());

        final JsonObject materialAdded = receiveMigratedCaseFileHelper.nextMaterialAdded(addMaterialHelper).payloadAsJsonObject();
        final String receivedDateTime = materialAdded.getString("receivedDateTime");
        assertThat(ZonedDateTime.parse(receivedDateTime).toInstant(), is(libraUploadDateTime.toInstant()));
        assertThat(materialAdded.containsKey("uploadDateTime"), is(false));

        // Material echoes back the ccMetadata pcfdlrm sent it, whose receivedDateTime is the LIBRA upload date.
        final String materialId = randomUUID().toString();
        sendMaterialAdded(createMaterialAddedPayload(materialId, caseId, defendantId, materialAdded.getString("documentCategory"), receivedDateTime));

        receiveMigratedCaseFileHelper.verifyMigratedCaseFileReceived(addMaterialHelper, submissionId);
        receiveMigratedCaseFileHelper.triggerAcceptMigratedCase(caseId);

        final JsonObject event = receiveMigratedCaseFileHelper.nextMaterialReadyForCourtDocument(addMaterialHelper).payloadAsJsonObject();
        assertThat(event.getString("materialId"), is(materialId));
        final JsonObject material = event.getJsonObject("courtDocument").getJsonArray("materials").getJsonObject(0);
        assertThat(ZonedDateTime.parse(material.getString("receivedDateTime")).toInstant(), is(libraUploadDateTime.toInstant()));
        assertThat(material.containsKey("uploadDateTime"), is(false));

        receiveMigratedCaseFileHelper.verifyMigratedCaseAccepted(addMaterialHelper, submissionId, caseId, caseUrn);
    }

    // A migrated LIBRA IDPC (bundle 1) is not unbundled: it is uploaded and sent to Progression once, whole,
    // in the IDPC section, and never marked as an unbundled document. Upload location 32 is unique across the run.
    @Test
    void shouldStoreLibraIdpcBundleWholeInIdpcSectionOnAccept() {
        final String submissionId = UUID.randomUUID().toString();
        final String caseId = UUID.randomUUID().toString();
        final String defendantId = UUID.randomUUID().toString();
        final String caseUrn = RandomStringUtils.secure().nextAlphanumeric(10);
        final String idpcLocation = "http://inazure/secrets/32";

        final String staticPayLoad = getStringFromResource("command-json/pcfdlrm.command.receive-migrated-case-file-with-allocation-decision.json")
                .replace("SUBMISSION_ID", submissionId)
                .replace("CASE_ID", caseId)
                .replace("CASE_URN", caseUrn)
                .replace("DEFENDANT_ID", defendantId)
                .replace("HEARING_DATE", LocalDate.now().plusDays(1).toString())
                .replace("\"migrationSourceSystemName\": \"XHIBIT\"", "\"migrationSourceSystemName\": \"LIBRA\"");

        final JsonObject receiveMigratedCaseFile = JsonObjects.createReader(new StringReader(staticPayLoad)).readObject();
        receiveMigratedCaseFileHelper.receiveMigratedCaseFile(JsonObjects.createObjectBuilder(receiveMigratedCaseFile)
                .add("materials", JsonObjects.createArrayBuilder().add(createObjectBuilder()
                        .add("id", randomUUID().toString())
                        .add("azureLocation", idpcLocation)
                        .add("fileName", "bundle-1.pdf")
                        .add("fileType", "1")
                        .add("documentType", 2)))
                .build()
                .toString());

        final JsonObject materialAdded = receiveMigratedCaseFileHelper.nextMaterialAdded(addMaterialHelper).payloadAsJsonObject();
        assertThat(materialAdded.getString("sectionCode"), is("IDPC"));
        assertThat(materialAdded.getString("documentCategory"), is("Defendant level"));
        assertThat(materialAdded.getString("documentTypeId"), is(LIBRA_BUNDLE_DOCUMENT_TYPE_IDS.get("1")));
        assertThat(materialAdded.getJsonObject("material").getString("documentType"), is("IDPC bundle"));
        assertThat(materialAdded.getJsonObject("material").containsKey("isUnbundledDocument"), is(false));

        final JsonObject upload = receiveMigratedCaseFileHelper.uploadFileRequestsFor(idpcLocation, 1).get(0);
        assertThat(upload.containsKey("isUnbundledDocument"), is(false));
        assertThat(upload.getJsonObject("_metadata").getJsonObject("ccMetadata").getString("sectionCode"), is("IDPC"));

        final String materialId = randomUUID().toString();
        sendMaterialAdded(createMaterialAddedPayload(materialId, caseId, defendantId, "Defendant level", null, LIBRA_BUNDLE_DOCUMENT_TYPE_IDS.get("1")));

        receiveMigratedCaseFileHelper.verifyMigratedCaseFileReceived(addMaterialHelper, submissionId);
        receiveMigratedCaseFileHelper.triggerAcceptMigratedCase(caseId);

        final JsonObject materialReady = receiveMigratedCaseFileHelper.nextMaterialReadyForCourtDocument(addMaterialHelper).payloadAsJsonObject();
        assertThat(materialReady.getString("materialId"), is(materialId));

        final Map<String, JsonObject> addCourtDocumentRequests = receiveMigratedCaseFileHelper.addCourtDocumentRequestsByMaterialIdFor(caseId, 1);
        assertThat(addCourtDocumentRequests.keySet(), is(Set.of(materialId)));
        final JsonObject addCourtDocument = addCourtDocumentRequests.get(materialId);
        final JsonObject courtDocument = addCourtDocument.getJsonObject("courtDocument");
        assertThat(addCourtDocument.containsKey("isUnbundledDocument"), is(false));
        assertThat(courtDocument.containsKey("isUnbundledDocument"), is(false));
        assertThat(courtDocument.getString("documentTypeId"), is(LIBRA_BUNDLE_DOCUMENT_TYPE_IDS.get("1")));
        assertThat(courtDocument.getJsonArray("materials").size(), is(1));
        assertThat(courtDocument.getJsonObject("documentCategory").getJsonObject("defendantDocument").getJsonArray("defendants").getString(0), is(defendantId));
        assertThat(courtDocument.getJsonObject("documentCategory").getJsonObject("defendantDocument").getJsonArray("defendants").size(), is(1));

        receiveMigratedCaseFileHelper.verifyMigratedCaseAccepted(addMaterialHelper, submissionId, caseId, caseUrn);
    }

    // A LIBRA material whose bundle code has no section is filed under "Private section - Judges & HMCTS",
    // and a mapped one keeps its own. Bundle 0 is in reference data with no target section, bundle 18 is not in
    // reference data at all, and bundle 3 is mapped. Upload locations 33-35 are unique across the run.
    @Test
    void shouldStoreUnmappedLibraMaterialInPrivateSectionOnAccept() {
        final String submissionId = UUID.randomUUID().toString();
        final String caseId = UUID.randomUUID().toString();
        final String defendantId = UUID.randomUUID().toString();
        final String caseUrn = RandomStringUtils.secure().nextAlphanumeric(10);
        final Map<String, String> bundleToLocation = Map.of(
                "0", "http://inazure/secrets/33",
                "18", "http://inazure/secrets/34",
                "3", "http://inazure/secrets/35");

        final String staticPayLoad = getStringFromResource("command-json/pcfdlrm.command.receive-migrated-case-file-with-allocation-decision.json")
                .replace("SUBMISSION_ID", submissionId)
                .replace("CASE_ID", caseId)
                .replace("CASE_URN", caseUrn)
                .replace("DEFENDANT_ID", defendantId)
                .replace("HEARING_DATE", LocalDate.now().plusDays(1).toString())
                .replace("\"migrationSourceSystemName\": \"XHIBIT\"", "\"migrationSourceSystemName\": \"LIBRA\"");

        final JsonArrayBuilder materials = JsonObjects.createArrayBuilder();
        for (final String bundle : List.of("0", "18", "3")) {
            materials.add(createObjectBuilder()
                    .add("id", randomUUID().toString())
                    .add("azureLocation", bundleToLocation.get(bundle))
                    .add("fileName", "bundle-" + bundle + ".pdf")
                    .add("fileType", bundle)
                    .add("documentType", 2));
        }
        final JsonObject receiveMigratedCaseFile = JsonObjects.createReader(new StringReader(staticPayLoad)).readObject();
        receiveMigratedCaseFileHelper.receiveMigratedCaseFile(JsonObjects.createObjectBuilder(receiveMigratedCaseFile)
                .add("materials", materials)
                .build()
                .toString());

        final Map<String, String> materialIdToBundle = new HashMap<>();
        for (int i = 0; i < bundleToLocation.size(); i++) {
            final JsonObject materialAdded = receiveMigratedCaseFileHelper.nextMaterialAdded(addMaterialHelper).payloadAsJsonObject();
            final JsonObject material = materialAdded.getJsonObject("material");
            final String bundle = material.getString("fileType");
            final String level = materialAdded.getString("documentCategory");
            final String documentTypeId = materialAdded.getString("documentTypeId");
            final String sectionCode = materialAdded.getString("sectionCode");

            if ("3".equals(bundle)) {
                assertThat(sectionCode, is("WS"));
                assertThat(level, is("Case level"));
                assertThat(documentTypeId, is(LIBRA_BUNDLE_DOCUMENT_TYPE_IDS.get("3")));
            } else {
                assertThat("bundle " + bundle, sectionCode, is("PSJH"));
                assertThat("bundle " + bundle, level, is("Defendant level"));
                assertThat("bundle " + bundle, documentTypeId, is(PRIVATE_SECTION_DOCUMENT_TYPE_ID));
                assertThat("bundle " + bundle, material.getString("documentType"), is("Private section - Judges & HMCTS"));
            }

            final JsonObject upload = receiveMigratedCaseFileHelper.uploadFileRequestsFor(bundleToLocation.get(bundle), 1).get(0);
            assertThat("bundle " + bundle, upload.getJsonObject("_metadata").getJsonObject("ccMetadata").getString("sectionCode"), is(sectionCode));

            // Material echoes back the ccMetadata pcfdlrm sent it.
            final String materialId = randomUUID().toString();
            materialIdToBundle.put(materialId, bundle);
            sendMaterialAdded(createMaterialAddedPayload(materialId, caseId, defendantId, level, null, documentTypeId));
        }
        assertThat(Set.copyOf(materialIdToBundle.values()), is(bundleToLocation.keySet()));

        receiveMigratedCaseFileHelper.verifyMigratedCaseFileReceived(addMaterialHelper, submissionId);
        receiveMigratedCaseFileHelper.triggerAcceptMigratedCase(caseId);

        final Map<String, String> materialsNotYetReady = new HashMap<>(materialIdToBundle);
        for (int i = 0; i < bundleToLocation.size(); i++) {
            final JsonObject event = receiveMigratedCaseFileHelper.nextMaterialReadyForCourtDocument(addMaterialHelper).payloadAsJsonObject();
            materialsNotYetReady.remove(event.getString("materialId"));
        }
        assertThat(materialsNotYetReady.isEmpty(), is(true));

        final Map<String, JsonObject> addCourtDocumentRequests =
                receiveMigratedCaseFileHelper.addCourtDocumentRequestsByMaterialIdFor(caseId, bundleToLocation.size());
        assertThat(addCourtDocumentRequests.keySet(), is(materialIdToBundle.keySet()));
        for (final Map.Entry<String, JsonObject> request : addCourtDocumentRequests.entrySet()) {
            final String bundle = materialIdToBundle.get(request.getKey());
            final JsonObject courtDocument = request.getValue().getJsonObject("courtDocument");
            final JsonObject category = courtDocument.getJsonObject("documentCategory");

            if ("3".equals(bundle)) {
                assertThat(courtDocument.getString("documentTypeId"), is(LIBRA_BUNDLE_DOCUMENT_TYPE_IDS.get("3")));
                assertThat(category.getJsonObject("caseDocument").getString("prosecutionCaseId"), is(caseId));
                assertThat(category.containsKey("defendantDocument"), is(false));
            } else {
                assertThat("bundle " + bundle, courtDocument.getString("documentTypeId"), is(PRIVATE_SECTION_DOCUMENT_TYPE_ID));
                assertThat("bundle " + bundle, category.getJsonObject("defendantDocument").getJsonArray("defendants").getString(0), is(defendantId));
                assertThat("bundle " + bundle, category.getJsonObject("defendantDocument").getJsonArray("defendants").size(), is(1));
            }
        }

        receiveMigratedCaseFileHelper.verifyMigratedCaseAccepted(addMaterialHelper, submissionId, caseId, caseUrn);
    }

    private static String withLibraMaterials(final String payload) {
        final JsonObject receiveMigratedCaseFile = JsonObjects.createReader(new StringReader(payload)).readObject();
        final JsonArrayBuilder materials = JsonObjects.createArrayBuilder();
        // Locations 25-30 for the DD-43463 bundles; 31-35 are taken, so the LIBRA table codes (1001+) start at 36.
        int bundleUploadIndex = 25;
        int tableCodeUploadIndex = 36;
        for (final String bundle : LIBRA_BUNDLE_LEVELS.keySet().stream().sorted(Comparator.comparingInt(Integer::parseInt)).toList()) {
            final int uploadIndex = Integer.parseInt(bundle) < 1000 ? bundleUploadIndex++ : tableCodeUploadIndex++;
            materials.add(createObjectBuilder()
                    .add("id", randomUUID().toString())
                    .add("azureLocation", "http://inazure/secrets/" + uploadIndex)
                    .add("fileName", "bundle-" + bundle + ".pdf")
                    .add("fileType", bundle)
                    .add("documentType", 2));
        }
        return JsonObjects.createObjectBuilder(receiveMigratedCaseFile)
                .add("materials", materials)
                .build()
                .toString();
    }

    private void sendMaterialAdded(final JsonEnvelope materialAdded) {
        addMaterialHelper.sendMessage(materialAdded.metadata().name(), materialAdded);
    }

    @Test
    void shouldNotSetOffenceCustodyTimeLimitWhenCustodyStatusIsNotCustody() {

        final String submissionId = UUID.randomUUID().toString();

        final String caseId = UUID.randomUUID().toString();

        final String defendantId = UUID.randomUUID().toString();

        final String materialId = randomUUID().toString();

        final String caseUrn = RandomStringUtils.secure().nextAlphanumeric(10);

        final String offenceId = "550e8400-e29b-41d4-a716-446655440206";

        final String staticPayLoad = getStringFromResource("command-json/pcfdlrm.command.receive-migrated-case-file-custody-status-not-c-with-ctl.json")
                .replace("SUBMISSION_ID", submissionId)
                .replace("CASE_ID", caseId)
                .replace("CASE_URN", caseUrn)
                .replace("DEFENDANT_ID", defendantId)
                .replace("HEARING_DATE", LocalDate.now().plusDays(1).toString());

        receiveMigratedCaseFileHelper.receiveMigratedCaseFile(staticPayLoad);

        receiveMigratedCaseFileHelper.verifyReceiveMigratedCaseFileForSingleMaterial(addMaterialHelper, submissionId, new String[]{"23"}, "99");

        final JsonEnvelope materialAddedToMaterialContextPayload = createMaterialAddedPayload(materialId, caseId, defendantId);

        addMaterialHelper.sendMessage(materialAddedToMaterialContextPayload.metadata().name(), materialAddedToMaterialContextPayload);

        receiveMigratedCaseFileHelper.verifyCourtProceedingsInitiatedWithoutOffenceCustodyTimeLimit(caseUrn, offenceId);
    }

    @Test
    void receiveMigratedCaseFileWhenListedDefendantsDoNotMatchHearing() {
        final String submissionId = UUID.randomUUID().toString();
        final String caseId = UUID.randomUUID().toString();
        final String staticPayLoad = getStringFromResource("command-json/pcfdlrm.command.receive-migrated-case-file-xhibit-no-matching-defendants.json")
                .replace("SUBMISSION_ID", submissionId)
                .replace("CASE_ID", caseId)
                .replace("HEARING_DATE", LocalDate.now().plusDays(1).toString());
        receiveMigratedCaseFileHelper.receiveMigratedCaseFile(staticPayLoad);
        receiveMigratedCaseFileHelper.verifyCaseProcessed(addMaterialHelper, submissionId, NO_MATCHING_DEFENDANTS_WITH_HEARINGS_FOUND_FOR_HEARING);
    }

    // A future defendant date of birth is cleared, so the request sent to progression matches the same fixture.
    @ParameterizedTest
    @CsvSource({
            "command-json/pcfdlrm.command.receive-migrated-case-file-xhibit-no-material.json, no-material, false",
            "command-json/pcfdlrm.command.receive-migrated-case-file-libra-journey.json, libra-journey, false",
            "command-json/pcfdlrm.command.receive-migrated-case-file-libra-indicated-plea.json, libra-indicated-plea, false",
            "command-json/pcfdlrm.command.receive-migrated-case-file-libra-indicated-guilty-plea.json, libra-indicated-guilty-plea, false",
            "command-json/pcfdlrm.command.receive-migrated-case-file-xhibit-no-material.json, no-material, true",
            "command-json/pcfdlrm.command.receive-migrated-case-file-libra-journey.json, libra-journey, true"
    })
    void receiveMigratedCaseFileWithoutMaterialInitiatesCourtProceedings(final String commandJson, final String expectedFixture,
                                                                        final boolean futureDefendantDateOfBirth) {
        final String submissionId = UUID.randomUUID().toString();
        final String caseId = UUID.randomUUID().toString();
        final String caseUrn = RandomStringUtils.secure().nextAlphanumeric(10);
        final String staticPayLoad = getStringFromResource(commandJson)
                .replace("SUBMISSION_ID", submissionId)
                .replace("CASE_ID", caseId)
                .replace("CASE_URN", caseUrn)
                .replace("HEARING_DATE", LocalDate.now().plusDays(1).toString());
        final String payload = futureDefendantDateOfBirth ? withDefendantDateOfBirth(staticPayLoad, LocalDate.now().plusYears(1)) : staticPayLoad;
        receiveMigratedCaseFileHelper.receiveMigratedCaseFile(payload);
        receiveMigratedCaseFileHelper.verifyCourtProceedingsForCaseCreationHasBeenInitiated(caseUrn, expectedFixture);
    }

    private static String withDefendantDateOfBirth(final String payload, final LocalDate dateOfBirth) {
        final String dateOfBirthField = "\"dateOfBirth\": \"" + dateOfBirth + "\"";
        final String updated = payload.replace("\"selfDefinedInformation\": {", "\"selfDefinedInformation\": {" + dateOfBirthField + ",");
        assertThat(updated, containsString(dateOfBirthField));
        return updated;
    }

    @Test
    void receiveMigratedCaseFileWithAllHearingsSkipped() {
        final String submissionId = UUID.randomUUID().toString();
        final String caseId = UUID.randomUUID().toString();
        final String caseUrn = RandomStringUtils.secure().nextAlphanumeric(10);

        final String payload = getStringFromResource(
                "command-json/pcfdlrm.command.receive-migrated-case-file-xhibit-all-hearings-skipped.json")
                .replace("SUBMISSION_ID", submissionId)
                .replace("CASE_ID", caseId)
                .replace("CASE_URN", caseUrn)
                .replace("HEARING_DATE", LocalDate.now().plusDays(1).toString());

        receiveMigratedCaseFileHelper.receiveMigratedCaseFile(payload);

        await()
                .atMost(30, TimeUnit.SECONDS)
                .untilAsserted(() ->
                        assertThat(findAll(postRequestedFor(urlMatching(
                                "/progression-service/command/api/rest/progression/initiatecourtproceedings"))
                                .withRequestBody(containing(caseUrn))).size(), is(1)));

        assertThat(ReceiveMigratedCaseFileHelper.getLastLoggedRequest(caseUrn),
                not(containsString("listHearingRequests")));
    }

    @Test
    void receiveMigratedCaseFileWithXhibitFdHearingAndNoTimeDefaultsToTenAmLondon() {
        final String submissionId = UUID.randomUUID().toString();
        final String caseId = UUID.randomUUID().toString();
        final LocalDate hearingDate = LocalDate.now().plusDays(1);

        final String payload = getStringFromResource("command-json/pcfdlrm.command.receive-migrated-case-file-xhibit-fd-no-time.json")
                .replace("SUBMISSION_ID", submissionId)
                .replace("CASE_ID", caseId)
                .replace("CASE_URN", RandomStringUtils.secure().nextAlphanumeric(10))
                .replace("HEARING_DATE", hearingDate.toString());

        final String expectedUtcTime = LocalDateTime.of(hearingDate, LocalTime.of(10, 0))
                .atZone(ZoneId.of("Europe/London"))
                .withZoneSameInstant(ZoneOffset.UTC)
                .format(DateTimeFormatter.ofPattern("HH:mm:ss"));

        receiveMigratedCaseFileHelper.receiveMigratedCaseFile(payload);

        receiveMigratedCaseFileHelper.verifyMigratedCaseFileReceivedWithDefaultedHearingTime(addMaterialHelper, expectedUtcTime);
    }

    @Test
    void shouldMarkMigratedCaseAsProcessedWhenAcceptingAPreviouslyReceivedCase() {
        final String submissionId = UUID.randomUUID().toString();
        final String caseId = UUID.randomUUID().toString();
        final String caseUrn = RandomStringUtils.secure().nextAlphanumeric(10);

        final String receivePayload = getStringFromResource("command-json/pcfdlrm.command.receive-migrated-case-file-xhibit-no-material.json")
                .replace("SUBMISSION_ID", submissionId)
                .replace("CASE_ID", caseId)
                .replace("CASE_URN", caseUrn)
                .replace("HEARING_DATE", LocalDate.now().plusDays(1).toString());

        receiveMigratedCaseFileHelper.receiveMigratedCaseFile(receivePayload);
        receiveMigratedCaseFileHelper.verifyCourtProceedingsForCaseCreationHasBeenInitiated(caseUrn, "no-material");

        receiveMigratedCaseFileHelper.triggerAcceptMigratedCase(caseId);

        receiveMigratedCaseFileHelper.verifyMigratedCaseAccepted(addMaterialHelper, submissionId, caseId, caseUrn);
    }

    @Test
    void shouldRaiseMigratedCaseNotFoundInAutomationWhenAcceptingAnUnknownCase() {
        final String caseId = UUID.randomUUID().toString();

        receiveMigratedCaseFileHelper.triggerAcceptMigratedCase(caseId);

        receiveMigratedCaseFileHelper.verifyMigratedCaseNotFoundInAutomation(addMaterialHelper);
    }

    private static void stubWireMocks() {
        stubGetDocumentsTypeAccess("stub-data/referencedata.get-all-document-type-access.json");
    }

    private JsonEnvelope createMaterialAddedPayload(final String materialId, final String caseId, final String defendantId) {
        return createMaterialAddedPayload(materialId, caseId, defendantId, "Case level");
    }

    private JsonEnvelope createMaterialAddedPayload(final String materialId, final String caseId, final String defendantId, final String documentCategory) {
        return createMaterialAddedPayload(materialId, caseId, defendantId, documentCategory, null);
    }

    private JsonEnvelope createMaterialAddedPayload(final String materialId, final String caseId, final String defendantId,
                                                    final String documentCategory, final String receivedDateTime) {
        return createMaterialAddedPayload(materialId, caseId, defendantId, documentCategory, receivedDateTime, randomUUID().toString());
    }

    private JsonEnvelope createMaterialAddedPayload(final String materialId, final String caseId, final String defendantId,
                                                    final String documentCategory, final String receivedDateTime, final String documentTypeId) {

        final Metadata metadata = JsonEnvelope
                .metadataFrom(getCCMetadataJsonObject(caseId, defendantId, documentCategory, receivedDateTime, documentTypeId))
                .build();

        final JsonObject payload = createObjectBuilder()
                .add("materialId", materialId)
                .add("fileDetails", createObjectBuilder()
                        .add("fileName", FILE_NAME)
                        .add("alfrescoAssetId", randomUUID().toString())
                        .add("mimeType", PDF_MIME_TYPE)
                        .build())
                .add("materialAddedDate", "2019-09-17T07:54:37.539Z")
                .build();

        return JsonEnvelope.envelopeFrom(metadata, payload);
    }

    private static JsonObject getCCMetadataJsonObject(final String caseId, final String defendantId, final String documentCategory,
                                                      final String receivedDateTime, final String documentTypeId) {
        final JsonObjectBuilder ccMetadata = createObjectBuilder()
                .add("caseId", caseId)
                .add("defendantId", defendantId)
                .add("documentCategory", documentCategory)
                .add("documentTypeDescription", "SJPN")
                .add("documentTypeId", documentTypeId)
                .add("fileCloudLocation", "azure.net")
                .add("receivedDateTime", receivedDateTime != null ? receivedDateTime : ZonedDateTime.now().toOffsetDateTime().toString())
                .add("isCpsCase", false);
        return JsonObjects
                .createObjectBuilder(metadataBuilder()
                        .withId(randomUUID())
                        .withName("material.material-added")
                        .build().asJsonObject())
                .add("ccMetadata", ccMetadata)
                .build();
    }

}
