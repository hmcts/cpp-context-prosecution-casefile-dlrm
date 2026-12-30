package uk.gov.moj.cpp.pcfdlrm.aggregate;

import static java.util.Collections.singletonList;
import static org.hamcrest.CoreMatchers.instanceOf;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarioInputs.allocationDecisionDateInput;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarioInputs.arrestDateInput;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarioInputs.createMigratedMaterials;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarioInputs.futureCommittedDateInput;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarioInputs.libraAllocationDecisionDateInput;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarioInputs.libraArrestDateInput;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarioInputs.libraBadPleaCodeInput;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarioInputs.libraCustodyStatusInput;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarioInputs.libraDateOfBirthInput;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarioInputs.libraFutureChargeDateInput;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarioInputs.libraNotGuiltyMissingPleaDateInput;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarioInputs.missingEndDateInput;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarioInputs.noMaterialsInput;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarioInputs.xhibitDateOfBirthInput;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarios.FUTURE_DATE;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarios.FUTURE_DATE_OF_HEARING_EXCLUSIONS;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarios.FUTURE_HEARING_DATE_GMT;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarios.FUTURE_WEEK_COMMENCING_START_DATE;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarios.FUTURE_WEEK_COMMENCING_START_DATE_EXCLUSIONS;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarios.HEARING_DEFENDANT_VALIDATION_NOISE;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarios.HEARING_DEFENDANT_VALIDATION_NOISE_LIBRA;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarios.PLEA_DATE_ANCHOR;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarios.warning;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.MigratedCaseFileAggregate.HEARING_VALIDATION;
import static uk.gov.moj.cpp.pcfdlrm.aggregate.MigratedCaseFileAggregate.MISSING_OR_INVALID_CUSTODY_STATUS;
import static uk.gov.moj.cpp.pcfdlrm.builder.ObjectBuilder.buildMigratedCaseDetails;
import static uk.gov.moj.cpp.pcfdlrm.builder.ObjectBuilder.buildProsecution;
import static uk.gov.moj.cpp.pcfdlrm.builder.ObjectBuilder.buildReceiveMigratedCaseFile;
import static uk.gov.moj.cpp.pcfdlrm.builder.SourceSystem.sourceSystem;
import static uk.gov.moj.cpp.pcfdlrm.builder.TestConstants.CASE_ID;
import static uk.gov.moj.cpp.pcfdlrm.builder.TestConstants.DEFENDANT_ID;
import static uk.gov.moj.cpp.pcfdlrm.builder.TestConstants.DEFENDANT_ID2;
import static uk.gov.moj.cpp.pcfdlrm.builder.TestConstants.SOURCE_SYSTEM_LIBRA;
import static uk.gov.moj.cpp.pcfdlrm.builder.TestConstants.SOURCE_SYSTEM_LIBRA_IDENTIFIER;
import static uk.gov.moj.cpp.pcfdlrm.builder.TestConstants.SOURCE_SYSTEM_XHIBIT;
import static uk.gov.moj.cpp.pcfdlrm.builder.TestConstants.SOURCE_SYSTEM_XHIBIT_IDENDIFIER;
import static uk.gov.moj.cpp.pcfdlrm.test.FixtureLoader.fixture;
import static uk.gov.moj.cpp.pcfdlrm.test.WholePayloadMatcher.matchesWholePayload;
import static uk.gov.moj.cpp.pcfdlrm.validation.ProblemCode.COURTROOM_ID_INVALID;
import static uk.gov.moj.cpp.prosecution.casefile.dlrm.json.schemas.DocumentCategoryLevel.CASE_LEVEL;
import static uk.gov.moj.cpp.prosecution.casefile.dlrm.json.schemas.DocumentCategoryLevel.DEFENDANT_LEVEL;
import static uk.gov.moj.cpp.prosecution.casefile.dlrm.json.schemas.Language.W;
import static uk.gov.moj.cpp.prosecution.casefile.dlrm.migrated.json.schemas.MigratedDefendant.migratedDefendant;

import uk.gov.justice.services.common.converter.ObjectToJsonObjectConverter;
import uk.gov.justice.services.common.converter.jackson.ObjectMapperProducer;
import uk.gov.moj.cpp.pcfdlrm.builder.SourceSystem;
import uk.gov.moj.cpp.pcfdlrm.domain.ProsecutionWithReferenceData;
import uk.gov.moj.cpp.pcfdlrm.event.MigratedCaseFileReceived;
import uk.gov.moj.cpp.pcfdlrm.event.MigratedCaseValidatedCreationPending;
import uk.gov.moj.cpp.pcfdlrm.event.MigratedCaseValidatedWithWarnings;
import uk.gov.moj.cpp.pcfdlrm.refdata.defendant.DefendantRefDataEnricher;
import uk.gov.moj.cpp.pcfdlrm.refdata.hearing.MigratedHearingRefDataEnricher;
import uk.gov.moj.cpp.pcfdlrm.refdata.proscase.CaseRefDataEnricher;
import uk.gov.moj.cpp.pcfdlrm.service.ReferenceDataQueryService;
import uk.gov.moj.cpp.pcfdlrm.validation.provider.CcProsecutionValidationRuleProvider;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.json.schemas.CaseDetails;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.json.schemas.CaseDocument;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.json.schemas.CourtDocument;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.json.schemas.CourtRoom;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.json.schemas.DefendantDocument;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.json.schemas.DocumentCategory;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.json.schemas.DocumentTypeAccessReferenceData;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.json.schemas.HearingType;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.json.schemas.HearingTypes;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.json.schemas.OrganisationUnitReferenceData;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.json.schemas.OrganisationUnitWithCourtroomsReferenceData;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.json.schemas.Prosecution;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.migrated.json.schemas.ListedDefendant;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.migrated.json.schemas.MigratedCaseDetails;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.migrated.json.schemas.MigratedDefendant;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.migrated.json.schemas.MigratedHearing;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.migrated.json.schemas.MigratedMaterial;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.migrated.json.schemas.MigratedWeekCommencingDate;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.migrated.json.schemas.MigrationSourceSystem;
import uk.gov.moj.cpp.prosecution.casefile.dlrm.migrated.json.schemas.ReceiveMigratedCaseFile;
import uk.gov.moj.cps.prosecution.casefile.dlrm.domain.event.MaterialAdded;
import uk.gov.moj.cps.prosecution.casefile.dlrm.domain.event.MaterialAddedPendingProcess;
import uk.gov.moj.cps.prosecution.casefile.dlrm.domain.event.MaterialReadyForCourtDocument;
import uk.gov.moj.cps.prosecution.casefile.dlrm.domain.event.MigratedCaseFileProcessed;
import uk.gov.moj.cps.prosecution.casefile.dlrm.domain.event.MigratedCaseNotFoundInAutomation;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import org.apache.commons.lang3.tuple.ImmutablePair;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.MockedStatic;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MigratedCaseFileAggregateTest {

    private static final String SHOULD_RAISE_MIGRATED_CASE_NOT_FOUND_IN_AUTOMATION = "shouldRaiseMigratedCaseNotFoundInAutomation()";

    private static final String SHOULD_RAISE_EVENT_ON_MATERIAL_ADDED_POST_PROCESSING = "shouldRaiseEventOnMaterialAddedPostProcessing()";

    @InjectMocks
    private MigratedCaseFileAggregate migratedCaseFileAggregate;

    private ProsecutionWithReferenceData prosecutionWithReferenceData;

    @Mock
    private CaseRefDataEnricher caseRefDataEnricher;

    @Mock
    private DefendantRefDataEnricher defendantRefDataEnricher;

    @Mock
    private ReferenceDataQueryService referenceDataQueryService;

    @Mock
    private CourtDocument courtDocument;

    @Mock
    private MigratedHearingRefDataEnricher migratedHearingRefDataEnricher;

    @BeforeEach
    void beforeEach(TestInfo testInfo) {
        if (testInfo.getDisplayName().equalsIgnoreCase(SHOULD_RAISE_MIGRATED_CASE_NOT_FOUND_IN_AUTOMATION) ||
                testInfo.getDisplayName().equalsIgnoreCase(SHOULD_RAISE_EVENT_ON_MATERIAL_ADDED_POST_PROCESSING)
        )
            return;

        prosecutionWithReferenceData = new ProsecutionWithReferenceData(
                Prosecution.prosecution()
                        .withCaseDetails(CaseDetails.caseDetails().withReceiptType("Either way case").build())
                        .build());
    }

    @Test
    void shouldRaiseEventOnMaterialAddedPostProcessing() {
        final List<MigratedMaterial> migratedMaterials = createMigratedMaterials(1, "pdf");
        final MigratedCaseDetails migCaseDetails = buildMigratedCaseDetails("MALE", "YYYY", W.name(), null, null, null, null, sourceSystem(SOURCE_SYSTEM_XHIBIT, SOURCE_SYSTEM_XHIBIT_IDENDIFIER));

        final Prosecution amendedprosecution = buildProsecution(migCaseDetails, CaseDetails.caseDetails().build());
        final ReceiveMigratedCaseFile receiveMigratedCase = buildReceiveMigratedCaseFile(migCaseDetails, migratedMaterials);

        prosecutionWithReferenceData = new ProsecutionWithReferenceData(amendedprosecution);

        receiveMigratedCaseFile(receiveMigratedCase, prosecutionWithReferenceData);

        final ObjectToJsonObjectConverter objectToJsonObjectConverter = new ObjectToJsonObjectConverter(new ObjectMapperProducer().objectMapper());

        final List<Object> firstCall = migratedCaseFileAggregate.materialAddedPostProcessing(courtDocument,
                UUID.fromString("c1c1c1c1-1111-4111-8111-111111111111")).toList();
        assertThat(firstCall, hasSize(1));
        assertThat(firstCall.get(0), instanceOf(MaterialAddedPendingProcess.class));
        assertThat(objectToJsonObjectConverter.convert(firstCall.get(0)).toString(),
                matchesWholePayload(fixture("json/aggregate/material-added-pending-process-call1.json"), List.of()));

        final List<Object> secondCall = migratedCaseFileAggregate.materialAddedPostProcessing(courtDocument,
                UUID.fromString("c2c2c2c2-2222-4222-8222-222222222222")).toList();
        assertThat(secondCall, hasSize(1));
        assertThat(secondCall.get(0), instanceOf(MaterialAddedPendingProcess.class));
        assertThat(objectToJsonObjectConverter.convert(secondCall.get(0)).toString(),
                matchesWholePayload(fixture("json/aggregate/material-added-pending-process-call2.json"), List.of()));
    }

    @Test
    void shouldRaiseMigratedCaseNotFoundInAutomation() {
        final List<Object> eventStream = migratedCaseFileAggregate.acceptMigratedCase().toList();

        assertThat(eventStream, hasSize(1));
        assertThat(eventStream.get(0), instanceOf(MigratedCaseNotFoundInAutomation.class));

        final ObjectToJsonObjectConverter objectToJsonObjectConverter = new ObjectToJsonObjectConverter(new ObjectMapperProducer().objectMapper());
        assertThat(objectToJsonObjectConverter.convert(eventStream.get(0)).toString(),
                matchesWholePayload(fixture("json/aggregate/migrated-case-not-found-in-automation.json"), List.of()));
    }

    // DD-43463: a LIBRA case-level court document has no defendantDocument and is passed through as is.
    @Test
    void shouldPassLibraCaseLevelCourtDocumentThroughOnAccept() {
        final CourtDocument caseLevelDocument = CourtDocument.courtDocument()
                .withDocumentCategory(DocumentCategory.documentCategory()
                        .withCaseDocument(CaseDocument.caseDocument().withProsecutionCaseId(CASE_ID).build())
                        .build())
                .build();

        final MaterialReadyForCourtDocument event = acceptWithCourtDocument(sourceSystem(SOURCE_SYSTEM_LIBRA, SOURCE_SYSTEM_LIBRA_IDENTIFIER), caseLevelDocument);

        assertThat(event.getCourtDocument(), is(caseLevelDocument));
    }

    // DD-43463: a defendant-level court document lists all case defendants on accept, for XHIBIT and LIBRA (unchanged).
    @ParameterizedTest
    @MethodSource("sourceSystems")
    void shouldAttachAllCaseDefendantsToDefendantLevelCourtDocumentOnAccept(final SourceSystem sourceSystem) {
        final CourtDocument defendantLevelDocument = CourtDocument.courtDocument()
                .withDocumentCategory(DocumentCategory.documentCategory()
                        .withDefendantDocument(DefendantDocument.defendantDocument()
                                .withProsecutionCaseId(CASE_ID)
                                .withDefendants(List.of(DEFENDANT_ID))
                                .build())
                        .build())
                .build();

        final MaterialReadyForCourtDocument event = acceptWithCourtDocument(sourceSystem, defendantLevelDocument);

        final List<UUID> caseDefendantIds = caseDetails(sourceSystem).getDefendants().stream().map(MigratedDefendant::getId).toList();
        assertThat(event.getCourtDocument().getDocumentCategory().getDefendantDocument().getDefendants(), is(caseDefendantIds));
        assertThat(event.getCourtDocument().getDocumentCategory().getDefendantDocument().getProsecutionCaseId(), is(CASE_ID));
    }

    private static Stream<Arguments> sourceSystems() {
        return Stream.of(
                Arguments.of(sourceSystem(SOURCE_SYSTEM_XHIBIT, SOURCE_SYSTEM_XHIBIT_IDENDIFIER)),
                Arguments.of(sourceSystem(SOURCE_SYSTEM_LIBRA, SOURCE_SYSTEM_LIBRA_IDENTIFIER)));
    }

    // Two defendants, so "all case defendants" is distinguishable from the one on the incoming court document.
    private static MigratedCaseDetails caseDetails(final SourceSystem sourceSystem) {
        final MigratedCaseDetails details = buildMigratedCaseDetails("MALE", "YYYY", W.name(), null, null, null, null, sourceSystem);
        final MigratedDefendant firstDefendant = details.getDefendants().get(0);
        return MigratedCaseDetails.migratedCaseDetails()
                .withValuesFrom(details)
                .withDefendants(List.of(firstDefendant, migratedDefendant().withValuesFrom(firstDefendant).withId(DEFENDANT_ID2).build()))
                .build();
    }

    private MaterialReadyForCourtDocument acceptWithCourtDocument(final SourceSystem sourceSystem, final CourtDocument courtDocument) {
        migratedCaseFileAggregate.apply(MigratedCaseFileReceived.migratedCaseFileReceived()
                .withMigratedCaseSubmission(buildReceiveMigratedCaseFile(caseDetails(sourceSystem), List.of()))
                .build());
        migratedCaseFileAggregate.apply(MaterialAddedPendingProcess.materialAddedPendingProcess()
                .withMaterialId(UUID.fromString("c1c1c1c1-1111-4111-8111-111111111111"))
                .withCourtDocument(courtDocument)
                .build());

        final List<MaterialReadyForCourtDocument> events = migratedCaseFileAggregate.acceptMigratedCase()
                .filter(MaterialReadyForCourtDocument.class::isInstance)
                .map(MaterialReadyForCourtDocument.class::cast)
                .toList();
        assertThat(events, hasSize(1));
        return events.get(0);
    }

    @Test
    void shouldSetReceivedDateTimeFromMigratedMaterialReceivedDateTime() {
        final ZonedDateTime libraUploadDateTime = ZonedDateTime.parse("2019-03-14T10:22:31.107Z");
        final MigratedMaterial migratedMaterial = MigratedMaterial.migratedMaterial()
                .withValuesFrom(createMigratedMaterials(1, "pdf").get(0))
                .withReceivedDateTime(libraUploadDateTime)
                .build();

        assertThat(receiveSingleMaterial(migratedMaterial).getReceivedDateTime(), is(libraUploadDateTime));
    }

    @Test
    void shouldSetReceivedDateTimeToNowWhenMigratedMaterialHasNoReceivedDateTime() {
        final ZonedDateTime before = ZonedDateTime.now();

        final ZonedDateTime receivedDateTime = receiveSingleMaterial(createMigratedMaterials(1, "pdf").get(0)).getReceivedDateTime();

        assertThat(receivedDateTime.isBefore(before), is(false));
    }

    private MaterialAdded receiveSingleMaterial(final MigratedMaterial migratedMaterial) {
        final MigratedCaseDetails migCaseDetails = buildMigratedCaseDetails("MALE", "YYYY", W.name(), null, null, null, null, sourceSystem(SOURCE_SYSTEM_LIBRA, SOURCE_SYSTEM_LIBRA_IDENTIFIER));
        final ReceiveMigratedCaseFile receiveMigratedCase = buildReceiveMigratedCaseFile(migCaseDetails, singletonList(migratedMaterial));
        prosecutionWithReferenceData = new ProsecutionWithReferenceData(buildProsecution(migCaseDetails, CaseDetails.caseDetails().build()));

        final List<MaterialAdded> materialsAdded = receiveMigratedCaseFile(receiveMigratedCase, prosecutionWithReferenceData).stream()
                .filter(MaterialAdded.class::isInstance)
                .map(MaterialAdded.class::cast)
                .toList();

        assertThat(materialsAdded, hasSize(1));
        return materialsAdded.get(0);
    }

    @Test
    void shouldFileUnmappedLibraMaterialUnderPrivateSection() {
        final List<MaterialAdded> materialsAdded = receiveMaterials(SOURCE_SYSTEM_LIBRA,
                List.of(migratedMaterialWithFileType("18", "azure/unmapped.pdf")),
                getSections(), getDocumentMetadataReferenceDataList());

        assertThat(materialsAdded, hasSize(1));
        assertFiledUnderPrivateSection(materialsAdded.get(0), "18");
    }

    @Test
    void shouldKeepMappedLibraSectionAlongsideUnmappedMaterial() {
        final List<DocumentTypeAccessReferenceData> documentTypeAccess = List.of(
                getDocumentMetadataReferenceDataList().get(0),
                new DocumentTypeAccessReferenceData(false, null, "Case level",
                        UUID.fromString("e3e3e3e3-3333-4333-8333-333333333333"), "Witness Statements", "WS", null, null, null));

        final List<MaterialAdded> materialsAdded = receiveMaterials(SOURCE_SYSTEM_LIBRA,
                List.of(migratedMaterialWithFileType("3", "azure/mapped.pdf"), migratedMaterialWithFileType("0", "azure/unmapped.pdf")),
                getSections(), documentTypeAccess);

        assertThat(materialsAdded, hasSize(2));
        final MaterialAdded mapped = materialsAdded.get(0);
        assertThat(mapped.getSectionCode(), is("WS"));
        assertThat(mapped.getDocumentType(), is("Witness Statements"));
        assertThat(mapped.getDocumentTypeId(), is("e3e3e3e3-3333-4333-8333-333333333333"));
        assertThat(mapped.getMaterial().getFileType(), is("3"));
        assertFiledUnderPrivateSection(materialsAdded.get(1), "0");
    }

    @Test
    void shouldStillThrowForUnmappedLibraMaterialWhenNoPrivateSectionInReferenceData() {
        final List<DocumentTypeAccessReferenceData> noPrivateSection = List.of(
                new DocumentTypeAccessReferenceData(false, null, "Case level",
                        UUID.randomUUID(), "Witness Statements", "WS", null, null, null));
        final List<MigratedMaterial> materials = List.of(migratedMaterialWithFileType("18", "azure/unmapped.pdf"));
        final Map<String, ImmutablePair<String, String>> sections = getSections();

        final MigratedCaseFileAggregate.NotYetImplementedException exception = assertThrows(MigratedCaseFileAggregate.NotYetImplementedException.class,
                () -> receiveMaterials(SOURCE_SYSTEM_LIBRA, materials, sections, noPrivateSection));
        assertEquals("File type matching cps bundle code is not found in map", exception.getMessage());
    }

    @Test
    void shouldStillThrowForUnmappedXhibitMaterial() {
        final Map<String, ImmutablePair<String, String>> sectionsWithout99 = Map.of("3", ImmutablePair.of("WS", "Witness Statements"));
        final List<MigratedMaterial> materials = List.of(migratedMaterialWithFileType("99", "azure/record-sheet.pdf"));
        final List<DocumentTypeAccessReferenceData> documentTypeAccess = getDocumentMetadataReferenceDataList();

        final MigratedCaseFileAggregate.NotYetImplementedException exception = assertThrows(MigratedCaseFileAggregate.NotYetImplementedException.class,
                () -> receiveMaterials(SOURCE_SYSTEM_XHIBIT, materials, sectionsWithout99, documentTypeAccess));
        assertEquals("File type matching cps bundle code is not found in map", exception.getMessage());
    }

    // DD-44070, DD-44071: LIBRA codes from 1001 onward are mapped by LibraSectionCodes, not parent bundle.
    @ParameterizedTest(name = "LIBRA fileType {0} -> {1}")
    @CsvSource({
            "1001, SFR, Streamlined Forensic reports",
            "1002, CM, Case Management",
            "1003, WI, Witness Information",
            "1004, TD, Trial Documents",
            "1005, END, Electronic Notifications",
            "1006, CS, Case Summary",
            "1007, KWS, Key witness Statements",
            "1008, WS, Witness Statements",
            "1009, KE, Key Exhibits",
            "1010, TAI, Transcripts ABE interviews"})
    void shouldFileLibraMaterialUnderItsTableSection(final String fileType, final String sectionCode, final String section) {
        final UUID documentTypeId = UUID.nameUUIDFromBytes(sectionCode.getBytes(StandardCharsets.UTF_8));
        final List<DocumentTypeAccessReferenceData> documentTypeAccess = List.of(
                getDocumentMetadataReferenceDataList().get(0),
                new DocumentTypeAccessReferenceData(false, null, "Case level", documentTypeId, section, sectionCode, null, null, null));

        final List<MaterialAdded> materialsAdded = receiveMaterials(SOURCE_SYSTEM_LIBRA,
                List.of(migratedMaterialWithFileType(fileType, "azure/" + fileType + ".pdf")),
                getSections(), documentTypeAccess);

        assertThat(materialsAdded, hasSize(1));
        final MaterialAdded materialAdded = materialsAdded.get(0);
        assertThat(materialAdded.getSectionCode(), is(sectionCode));
        assertThat(materialAdded.getDocumentType(), is(section));
        assertThat(materialAdded.getDocumentTypeId(), is(documentTypeId.toString()));
        assertThat(materialAdded.getDocumentCategory(), is(CASE_LEVEL.toString()));
        assertThat(materialAdded.getMaterial().getFileType(), is(fileType));
    }

    // LIBRA codes below 1001 are not in LibraSectionCodes: parent bundle decides, and without its row they go to PSJH.
    @ParameterizedTest(name = "LIBRA fileType {0} -> {1} from parent bundle")
    @CsvSource({"1, IDPC", "2, MCEB", "3, WS", "6, UM", "8, WS", "9, EX"})
    void shouldResolveExistingLibraCodeFromParentBundle(final String fileType, final String sectionCode) {
        final String section = getSections().get(fileType).getRight();
        final List<DocumentTypeAccessReferenceData> documentTypeAccess = List.of(
                getDocumentMetadataReferenceDataList().get(0),
                new DocumentTypeAccessReferenceData(false, null, "Case level",
                        UUID.nameUUIDFromBytes(sectionCode.getBytes(StandardCharsets.UTF_8)), section, sectionCode, null, null, null));

        final List<MigratedMaterial> materials = List.of(migratedMaterialWithFileType(fileType, "azure/" + fileType + ".pdf"));

        final List<MaterialAdded> withParentBundle = receiveMaterials(SOURCE_SYSTEM_LIBRA, materials, getSections(), documentTypeAccess);
        assertThat(withParentBundle, hasSize(1));
        assertThat(withParentBundle.get(0).getSectionCode(), is(sectionCode));
        assertThat(withParentBundle.get(0).getDocumentType(), is(section));

        final List<MaterialAdded> withoutParentBundle = receiveMaterials(SOURCE_SYSTEM_LIBRA, materials, Map.of(), documentTypeAccess);
        assertThat(withoutParentBundle, hasSize(1));
        assertFiledUnderPrivateSection(withoutParentBundle.get(0), fileType);
    }

    // 4000 is in neither LibraSectionCodes nor parent bundle, so it takes the fallback.
    @Test
    void shouldFileLibraCodeNotInTableUnderPrivateSection() {
        final List<MaterialAdded> materialsAdded = receiveMaterials(SOURCE_SYSTEM_LIBRA,
                List.of(migratedMaterialWithFileType("4000", "azure/unknown.pdf")),
                getSections(), getDocumentMetadataReferenceDataList());

        assertThat(materialsAdded, hasSize(1));
        assertFiledUnderPrivateSection(materialsAdded.get(0), "4000");
    }

    @Test
    void shouldFileLibraTableCodeUnderPrivateSectionWhenSectionMissingFromReferenceData() {
        final List<MaterialAdded> materialsAdded = receiveMaterials(SOURCE_SYSTEM_LIBRA,
                List.of(migratedMaterialWithFileType("1006", "azure/case-summary.pdf")),
                getSections(), getDocumentMetadataReferenceDataList());

        assertThat(materialsAdded, hasSize(1));
        assertFiledUnderPrivateSection(materialsAdded.get(0), "1006");
    }

    private static void assertFiledUnderPrivateSection(final MaterialAdded materialAdded, final String receivedFileType) {
        assertThat(materialAdded.getSectionCode(), is("PSJH"));
        assertThat(materialAdded.getDocumentType(), is("Private section - Judges & HMCTS"));
        assertThat(materialAdded.getDocumentTypeId(), is("d2d2d2d2-2222-4222-8222-222222222222"));
        assertThat(materialAdded.getDocumentCategory(), is(DEFENDANT_LEVEL.toString()));
        assertThat(materialAdded.getMaterial().getDocumentType(), is("Private section - Judges & HMCTS"));
        assertThat(materialAdded.getMaterial().getFileType(), is(receivedFileType));
    }

    private static MigratedMaterial migratedMaterialWithFileType(final String fileType, final String azureLocation) {
        return MigratedMaterial.migratedMaterial()
                .withValuesFrom(createMigratedMaterials(1, "pdf").get(0))
                .withFileType(fileType)
                .withAzureLocation(azureLocation)
                .build();
    }

    private List<MaterialAdded> receiveMaterials(final String sourceSystemName, final List<MigratedMaterial> materials,
                                                 final Map<String, ImmutablePair<String, String>> sections,
                                                 final List<DocumentTypeAccessReferenceData> documentTypeAccess) {
        final String identifier = SOURCE_SYSTEM_LIBRA.equals(sourceSystemName) ? SOURCE_SYSTEM_LIBRA_IDENTIFIER : SOURCE_SYSTEM_XHIBIT_IDENDIFIER;
        final MigratedCaseDetails migCaseDetails = buildMigratedCaseDetails("MALE", "YYYY", W.name(), null, null, null, null, sourceSystem(sourceSystemName, identifier));
        prosecutionWithReferenceData = new ProsecutionWithReferenceData(buildProsecution(migCaseDetails));

        return migratedCaseFileAggregate.receiveMigratedCaseFile(new CaseProcessingArgs(
                        buildReceiveMigratedCaseFile(migCaseDetails, materials), prosecutionWithReferenceData,
                        List.of(caseRefDataEnricher), List.of(defendantRefDataEnricher),
                        referenceDataQueryService, sections,
                        documentTypeAccess, List.of(migratedHearingRefDataEnricher)))
                .filter(MaterialAdded.class::isInstance)
                .map(MaterialAdded.class::cast)
                .toList();
    }

    @Test
    void shouldClearUnknownFirstCourtHearingLocationAndRaiseCaseWarning() {
        when(referenceDataQueryService.retrieveOrganisationUnits("Z99ZZ99")).thenReturn(List.of());

        final List<Object> events = receiveWithFirstCourtHearingLocation("Z99ZZ99");

        final MigratedCaseFileReceived received = single(events, MigratedCaseFileReceived.class);
        assertThat(received.getReceiveMigratedCaseFile().getMigratedCaseDetails().getMigrationSourceSystem().getFirstCourtHearingLocation(), nullValue());
        assertThat(received.getReceiveMigratedCaseFile().getMigratedCaseDetails().getMigrationSourceSystem().getMigrationSourceSystemCaseIdentifier(), is(SOURCE_SYSTEM_LIBRA_IDENTIFIER));
        assertThat(events.stream()
                .filter(MigratedCaseValidatedWithWarnings.class::isInstance)
                .map(MigratedCaseValidatedWithWarnings.class::cast)
                .filter(warning -> "Case validation".equals(warning.getType()))
                .map(MigratedCaseValidatedWithWarnings::getMessage)
                .toList(), hasItem("FIRST_COURT_LOCATION_OUCODE_INVALID : [Z99ZZ99]"));
    }

    @Test
    void shouldKeepKnownFirstCourtHearingLocationWithoutWarning() {
        when(referenceDataQueryService.retrieveOrganisationUnits("B01LY00"))
                .thenReturn(List.of(OrganisationUnitReferenceData.organisationUnitReferenceData().build()));

        final List<Object> events = receiveWithFirstCourtHearingLocation("B01LY00");

        assertThat(single(events, MigratedCaseFileReceived.class).getReceiveMigratedCaseFile().getMigratedCaseDetails()
                .getMigrationSourceSystem().getFirstCourtHearingLocation(), is("B01LY00"));
        assertThat(events.stream()
                .filter(MigratedCaseValidatedWithWarnings.class::isInstance)
                .map(MigratedCaseValidatedWithWarnings.class::cast)
                .map(MigratedCaseValidatedWithWarnings::getMessage)
                .noneMatch(warning -> warning.startsWith("FIRST_COURT_LOCATION_OUCODE_INVALID")), is(true));
    }

    private List<Object> receiveWithFirstCourtHearingLocation(final String firstCourtHearingLocation) {
        final CaseFileInput input = noMaterialsInput(sourceSystem(SOURCE_SYSTEM_LIBRA, SOURCE_SYSTEM_LIBRA_IDENTIFIER));
        final ReceiveMigratedCaseFile command = input.receiveMigratedCaseFile();
        final MigratedCaseDetails details = command.getMigratedCaseDetails();
        final ReceiveMigratedCaseFile withLocation = ReceiveMigratedCaseFile.receiveMigratedCaseFile()
                .withValuesFrom(command)
                .withMigratedCaseDetails(MigratedCaseDetails.migratedCaseDetails()
                        .withValuesFrom(details)
                        .withMigrationSourceSystem(MigrationSourceSystem.migrationSourceSystem()
                                .withValuesFrom(details.getMigrationSourceSystem())
                                .withFirstCourtHearingLocation(firstCourtHearingLocation)
                                .build())
                        .build())
                .build();
        prosecutionWithReferenceData = input.prosecutionWithReferenceData();
        return receiveMigratedCaseFile(withLocation, prosecutionWithReferenceData);
    }

    private static <T> T single(final List<Object> events, final Class<T> type) {
        final List<T> matching = events.stream().filter(type::isInstance).map(type::cast).toList();
        assertThat(matching, hasSize(1));
        return matching.get(0);
    }

    // Call-argument check, not output — LIBRA must resolve to the LIBRA case rule set.
    @Test
    void shouldPassLibraSourceSystemNameToCaseValidationRules() {
        final CaseFileInput input = noMaterialsInput(sourceSystem(SOURCE_SYSTEM_LIBRA, SOURCE_SYSTEM_LIBRA_IDENTIFIER));
        prosecutionWithReferenceData = input.prosecutionWithReferenceData();

        try (MockedStatic<CcProsecutionValidationRuleProvider> mockedProvider =
                     mockStatic(CcProsecutionValidationRuleProvider.class, CALLS_REAL_METHODS)) {

            receiveMigratedCaseFile(input.receiveMigratedCaseFile(), prosecutionWithReferenceData);

            mockedProvider.verify(() -> CcProsecutionValidationRuleProvider.getCaseValidationRules(any(), eq(SOURCE_SYSTEM_LIBRA)));
        }
    }

    // AC-T3-3 — migrationSourceSystemName is not required by schema, so a null one is a real input.
    @Test
    void shouldNotThrowWhenMigrationSourceSystemNameIsAbsent() {
        final CaseFileInput input = noMaterialsInput(sourceSystem(null, "UNKNOWN-1"));
        prosecutionWithReferenceData = input.prosecutionWithReferenceData();

        assertDoesNotThrow(() -> receiveMigratedCaseFile(input.receiveMigratedCaseFile(), prosecutionWithReferenceData));
    }

    @Test
    void shouldThrowNotYetImplementedWhenMaterialValidationFails() {

        List<DocumentTypeAccessReferenceData> documentMetadataReferenceDataList = List.of(
                new DocumentTypeAccessReferenceData(false, null, "Case level",
                        UUID.randomUUID(), "Witness Statements1", "WS1", null, null, null)
        );

        final List<MigratedMaterial> migratedMaterials = createMigratedMaterials(1, "pdf");
        final MigratedCaseDetails migCaseDetails = buildMigratedCaseDetails("MALE", "YYYY", W.name(), null, null, null, null, sourceSystem(SOURCE_SYSTEM_XHIBIT, SOURCE_SYSTEM_XHIBIT_IDENDIFIER));

        final Prosecution amendedprosecution = buildProsecution(migCaseDetails);

        prosecutionWithReferenceData = new ProsecutionWithReferenceData(amendedprosecution);

        final ReceiveMigratedCaseFile receiveMigratedCase = buildReceiveMigratedCaseFile(migCaseDetails, migratedMaterials);

        MigratedCaseFileAggregate.NotYetImplementedException exception = assertThrows(MigratedCaseFileAggregate.NotYetImplementedException.class, () ->
                migratedCaseFileAggregate.receiveMigratedCaseFile(new CaseProcessingArgs(
                        receiveMigratedCase,
                        prosecutionWithReferenceData,
                        List.of(caseRefDataEnricher),
                        List.of(defendantRefDataEnricher),
                        referenceDataQueryService,
                        getSections(),
                        documentMetadataReferenceDataList,
                        List.of(migratedHearingRefDataEnricher)
                ))
        );
        assertEquals("Only happy path implemented now", exception.getMessage());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {0, -1})
    void shouldNotRaiseCourtRoomIdWarningWhenHearingCourtRoomIdIsNotPositive(final Integer courtRoomId) {
        final MigratedCaseDetails migCaseDetailsWithHearing = buildCaseDetailsWithHearing(courtRoomId);
        final Prosecution amendedProsecution = buildProsecution(migCaseDetailsWithHearing);
        final ReceiveMigratedCaseFile receiveMigratedCase = buildReceiveMigratedCaseFile(migCaseDetailsWithHearing, createMigratedMaterials(1, "pdf"));

        prosecutionWithReferenceData = new ProsecutionWithReferenceData(amendedProsecution);
        when(referenceDataQueryService.retrieveOrganisationUnitWithCourtrooms("C50EX00"))
                .thenReturn(Optional.of(OrganisationUnitWithCourtroomsReferenceData.organisationUnitWithCourtroomsReferenceData()
                        .withCourtrooms(List.of(CourtRoom.courtRoom().withCourtroomId(1).build()))
                        .build()));

        final List<Object> eventStream = receiveMigratedCaseFile(receiveMigratedCase, prosecutionWithReferenceData);

        final boolean hasCourtRoomIdWarning = eventStream.stream()
                .filter(e -> e instanceof MigratedCaseValidatedWithWarnings)
                .map(e -> (MigratedCaseValidatedWithWarnings) e)
                .filter(e -> HEARING_VALIDATION.equals(e.getType()))
                .anyMatch(e -> e.getMessage().contains(COURTROOM_ID_INVALID.name()));

        assertThat(hasCourtRoomIdWarning, is(false));
    }

    @Test
    void shouldRaiseHearingWarningWhenCourtRoomIdIsPositiveAndDoesNotMatchCourtroom() {
        final MigratedCaseDetails migCaseDetailsWithHearing = buildCaseDetailsWithHearing(999);
        final Prosecution amendedProsecution = buildProsecution(migCaseDetailsWithHearing);
        final ReceiveMigratedCaseFile receiveMigratedCase = buildReceiveMigratedCaseFile(migCaseDetailsWithHearing, createMigratedMaterials(1, "pdf"));

        prosecutionWithReferenceData = new ProsecutionWithReferenceData(amendedProsecution);
        when(referenceDataQueryService.retrieveOrganisationUnitWithCourtrooms("C50EX00"))
                .thenReturn(Optional.of(OrganisationUnitWithCourtroomsReferenceData.organisationUnitWithCourtroomsReferenceData()
                        .withCourtrooms(List.of(CourtRoom.courtRoom().withCourtroomId(1).build()))
                        .build()));

        final List<Object> eventStream = receiveMigratedCaseFile(receiveMigratedCase, prosecutionWithReferenceData);

        final boolean hasCourtRoomIdWarning = eventStream.stream()
                .filter(e -> e instanceof MigratedCaseValidatedWithWarnings)
                .map(e -> (MigratedCaseValidatedWithWarnings) e)
                .filter(e -> HEARING_VALIDATION.equals(e.getType()))
                .anyMatch(e -> e.getMessage().contains(COURTROOM_ID_INVALID.name()));

        assertThat(hasCourtRoomIdWarning, is(true));
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarios#fixedHearingTimeDefaultingScenarios")
    void shouldDefaultHearingTimeTo10AmOnlyForFixedHearingWithNoWarnings(
            final String dateOfHearing,
            final String timeOfHearing,
            final String scenarioName,
            final List<ExpectedEvent> expected) {

        final MigratedCaseDetails migCaseDetails = buildMigratedCaseDetails("MALE", "FEMALE", W.name(), W.name(), null, null, null, sourceSystem(SOURCE_SYSTEM_XHIBIT, SOURCE_SYSTEM_XHIBIT_IDENDIFIER));
        final MigratedDefendant defendant = migratedDefendant()
                .withValuesFrom(migCaseDetails.getDefendants().get(0))
                .withProsecutorDefendantId("DEF-001")
                .withOffences(List.of())
                .build();
        final MigratedCaseDetails migCaseDetailsWithHearing = MigratedCaseDetails.migratedCaseDetails()
                .withValuesFrom(migCaseDetails)
                .withDefendants(List.of(defendant))
                .withHearings(List.of(
                        MigratedHearing.migratedHearing()
                                .withCourtHearingLocation("C50EX00")
                                .withCourtRoomId(235)
                                .withHearingType("SIT")
                                .withDateOfHearing(dateOfHearing)
                                .withTimeOfHearing(timeOfHearing)
                                .withListedDefendants(List.of(
                                        ListedDefendant.listedDefendant()
                                                .withProsecutorDefendantId("DEF-001")
                                                .withListedOffences(List.of())
                                                .build()))
                                .build()))
                .build();

        final Prosecution amendedProsecution = buildProsecution(migCaseDetailsWithHearing);
        final ReceiveMigratedCaseFile receiveMigratedCase = buildReceiveMigratedCaseFile(migCaseDetailsWithHearing, null);

        prosecutionWithReferenceData = new ProsecutionWithReferenceData(amendedProsecution);
        when(referenceDataQueryService.retrieveOrganisationUnitWithCourtrooms("C50EX00"))
                .thenReturn(Optional.of(OrganisationUnitWithCourtroomsReferenceData.organisationUnitWithCourtroomsReferenceData()
                        .withCourtrooms(List.of(CourtRoom.courtRoom().withCourtroomId(235).build()))
                        .build()));
        when(referenceDataQueryService.retrieveHearingTypes())
                .thenReturn(HearingTypes.hearingTypes()
                        .withHearingtypes(List.of(HearingType.hearingType().withHearingCode("SIT").build()))
                        .build());

        final List<Object> actual = receiveMigratedCaseFile(receiveMigratedCase, prosecutionWithReferenceData);

        assertEventsMatchExpected(actual, expected);
    }

    @Test
    void shouldDefaultHearingTimeTo10amForUnallocatedHearingWhenTimeNotProvided() {
        final MigratedCaseDetails migCaseDetails = buildMigratedCaseDetails("MALE", "FEMALE", W.name(), W.name(), null, null, null, sourceSystem(SOURCE_SYSTEM_XHIBIT, SOURCE_SYSTEM_XHIBIT_IDENDIFIER));
        final MigratedDefendant defendant = migratedDefendant()
                .withValuesFrom(migCaseDetails.getDefendants().get(0))
                .withProsecutorDefendantId("DEF-001")
                .withOffences(List.of())
                .build();
        final MigratedCaseDetails migCaseDetailsWithHearing = MigratedCaseDetails.migratedCaseDetails()
                .withValuesFrom(migCaseDetails)
                .withDefendants(List.of(defendant))
                .withHearings(List.of(
                        MigratedHearing.migratedHearing()
                                .withCourtHearingLocation("C50EX00")
                                .withHearingType("SIT")
                                .withDateOfHearing(FUTURE_HEARING_DATE_GMT)
                                .withListedDefendants(List.of(
                                        ListedDefendant.listedDefendant()
                                                .withProsecutorDefendantId("DEF-001")
                                                .withListedOffences(List.of())
                                                .build()))
                                .build()))
                .build();

        final Prosecution amendedProsecution = buildProsecution(migCaseDetailsWithHearing);
        final ReceiveMigratedCaseFile receiveMigratedCase = buildReceiveMigratedCaseFile(migCaseDetailsWithHearing, null);

        prosecutionWithReferenceData = new ProsecutionWithReferenceData(amendedProsecution);
        when(referenceDataQueryService.retrieveOrganisationUnitWithCourtrooms("C50EX00"))
                .thenReturn(Optional.of(OrganisationUnitWithCourtroomsReferenceData.organisationUnitWithCourtroomsReferenceData()
                        .withCourtrooms(List.of())
                        .build()));
        when(referenceDataQueryService.retrieveHearingTypes())
                .thenReturn(HearingTypes.hearingTypes()
                        .withHearingtypes(List.of(HearingType.hearingType().withHearingCode("SIT").build()))
                        .build());

        final List<Object> actual = receiveMigratedCaseFile(receiveMigratedCase, prosecutionWithReferenceData);

        final List<ExpectedEvent> expected = new ArrayList<>(HEARING_DEFENDANT_VALIDATION_NOISE);
        expected.add(new ExpectedEvent(MigratedCaseFileReceived.class, "json/aggregate/migrated-case-file-received-hearing-unallocated.json", Map.of("timeOfHearing", "10:00:00"), FUTURE_DATE_OF_HEARING_EXCLUSIONS));
        assertEventsMatchExpected(actual, expected);
    }

    @Test
    void shouldNotOverwriteHearingTimeForUnallocatedHearingWhenTimeProvided() {
        final MigratedCaseDetails migCaseDetails = buildMigratedCaseDetails("MALE", "FEMALE", W.name(), W.name(), null, null, null, sourceSystem(SOURCE_SYSTEM_XHIBIT, SOURCE_SYSTEM_XHIBIT_IDENDIFIER));
        final MigratedDefendant defendant = migratedDefendant()
                .withValuesFrom(migCaseDetails.getDefendants().get(0))
                .withProsecutorDefendantId("DEF-001")
                .withOffences(List.of())
                .build();
        final MigratedCaseDetails migCaseDetailsWithHearing = MigratedCaseDetails.migratedCaseDetails()
                .withValuesFrom(migCaseDetails)
                .withDefendants(List.of(defendant))
                .withHearings(List.of(
                        MigratedHearing.migratedHearing()
                                .withCourtHearingLocation("C50EX00")
                                .withHearingType("SIT")
                                .withDateOfHearing(FUTURE_HEARING_DATE_GMT)
                                .withTimeOfHearing("09:30")
                                .withListedDefendants(List.of(
                                        ListedDefendant.listedDefendant()
                                                .withProsecutorDefendantId("DEF-001")
                                                .withListedOffences(List.of())
                                                .build()))
                                .build()))
                .build();

        final Prosecution amendedProsecution = buildProsecution(migCaseDetailsWithHearing);
        final ReceiveMigratedCaseFile receiveMigratedCase = buildReceiveMigratedCaseFile(migCaseDetailsWithHearing, null);

        prosecutionWithReferenceData = new ProsecutionWithReferenceData(amendedProsecution);
        when(referenceDataQueryService.retrieveOrganisationUnitWithCourtrooms("C50EX00"))
                .thenReturn(Optional.of(OrganisationUnitWithCourtroomsReferenceData.organisationUnitWithCourtroomsReferenceData()
                        .withCourtrooms(List.of())
                        .build()));
        when(referenceDataQueryService.retrieveHearingTypes())
                .thenReturn(HearingTypes.hearingTypes()
                        .withHearingtypes(List.of(HearingType.hearingType().withHearingCode("SIT").build()))
                        .build());

        final List<Object> actual = receiveMigratedCaseFile(receiveMigratedCase, prosecutionWithReferenceData);

        final List<ExpectedEvent> expected = new ArrayList<>(HEARING_DEFENDANT_VALIDATION_NOISE);
        expected.add(new ExpectedEvent(MigratedCaseFileReceived.class, "json/aggregate/migrated-case-file-received-hearing-unallocated.json", Map.of("timeOfHearing", "09:30"), FUTURE_DATE_OF_HEARING_EXCLUSIONS));
        assertEventsMatchExpected(actual, expected);
    }

    @Test
    void shouldNotDefaultHearingTimeForWeekCommencingHearing() {
        final MigratedCaseDetails migCaseDetails = buildMigratedCaseDetails("MALE", "FEMALE", W.name(), W.name(), null, null, null, sourceSystem(SOURCE_SYSTEM_XHIBIT, SOURCE_SYSTEM_XHIBIT_IDENDIFIER));
        final MigratedDefendant defendant = migratedDefendant()
                .withValuesFrom(migCaseDetails.getDefendants().get(0))
                .withProsecutorDefendantId("DEF-001")
                .withOffences(List.of())
                .build();
        final MigratedCaseDetails migCaseDetailsWithHearing = MigratedCaseDetails.migratedCaseDetails()
                .withValuesFrom(migCaseDetails)
                .withDefendants(List.of(defendant))
                .withHearings(List.of(
                        MigratedHearing.migratedHearing()
                                .withCourtHearingLocation("C50EX00")
                                .withHearingType("SIT")
                                .withWeekCommencingDate(MigratedWeekCommencingDate.migratedWeekCommencingDate()
                                        .withStartDate(FUTURE_WEEK_COMMENCING_START_DATE)
                                        .withDuration(3)
                                        .build())
                                .withListedDefendants(List.of(
                                        ListedDefendant.listedDefendant()
                                                .withProsecutorDefendantId("DEF-001")
                                                .withListedOffences(List.of())
                                                .build()))
                                .build()))
                .build();

        final Prosecution amendedProsecution = buildProsecution(migCaseDetailsWithHearing);
        final ReceiveMigratedCaseFile receiveMigratedCase = buildReceiveMigratedCaseFile(migCaseDetailsWithHearing, null);

        prosecutionWithReferenceData = new ProsecutionWithReferenceData(amendedProsecution);
        when(referenceDataQueryService.retrieveHearingTypes())
                .thenReturn(HearingTypes.hearingTypes()
                        .withHearingtypes(List.of(HearingType.hearingType().withHearingCode("SIT").build()))
                        .build());

        final List<Object> actual = receiveMigratedCaseFile(receiveMigratedCase, prosecutionWithReferenceData);

        final List<ExpectedEvent> expected = new ArrayList<>(HEARING_DEFENDANT_VALIDATION_NOISE);
        expected.add(warning("Hearing validation", "COURT_HEARING_LOCATION_OUCODE_INVALID : [C50EX00]"));
        expected.add(new ExpectedEvent(MigratedCaseFileReceived.class, "json/aggregate/migrated-case-file-received-hearing-week-commencing.json", FUTURE_WEEK_COMMENCING_START_DATE_EXCLUSIONS));
        assertEventsMatchExpected(actual, expected);
    }

    // LIBRA row: hearing warning raised for LIBRA too (DD-43500). Its received fixture differs only by
    // migrationSourceSystem, since LIBRA now gets the same defendant fix-ups as XHIBIT.
    @ParameterizedTest
    @MethodSource("xhibitAndLibra")
    void shouldNotDefaultHearingTimeForUnscheduledHearing(final SourceSystem sourceSystem, final String receivedFixture, final List<ExpectedEvent> defendantValidationNoise) {
        final MigratedCaseDetails migCaseDetails = buildMigratedCaseDetails("MALE", "FEMALE", W.name(), W.name(), null, null, null, sourceSystem);
        final MigratedDefendant defendant = migratedDefendant()
                .withValuesFrom(migCaseDetails.getDefendants().get(0))
                .withProsecutorDefendantId("DEF-001")
                .withOffences(List.of())
                .build();
        final MigratedCaseDetails migCaseDetailsWithHearing = MigratedCaseDetails.migratedCaseDetails()
                .withValuesFrom(migCaseDetails)
                .withDefendants(List.of(defendant))
                .withHearings(List.of(
                        MigratedHearing.migratedHearing()
                                .withCourtHearingLocation("C50EX00")
                                .withHearingType("SIT")
                                .withListedDefendants(List.of(
                                        ListedDefendant.listedDefendant()
                                                .withProsecutorDefendantId("DEF-001")
                                                .withListedOffences(List.of())
                                                .build()))
                                .build()))
                .build();

        final Prosecution amendedProsecution = buildProsecution(migCaseDetailsWithHearing);
        final ReceiveMigratedCaseFile receiveMigratedCase = buildReceiveMigratedCaseFile(migCaseDetailsWithHearing, null);

        prosecutionWithReferenceData = new ProsecutionWithReferenceData(amendedProsecution);
        when(referenceDataQueryService.retrieveHearingTypes())
                .thenReturn(HearingTypes.hearingTypes()
                        .withHearingtypes(List.of(HearingType.hearingType().withHearingCode("SIT").build()))
                        .build());

        final List<Object> actual = receiveMigratedCaseFile(receiveMigratedCase, prosecutionWithReferenceData);

        final List<ExpectedEvent> expected = new ArrayList<>(defendantValidationNoise);
        expected.add(warning("Hearing validation", "COURT_HEARING_LOCATION_OUCODE_INVALID : [C50EX00]"));
        expected.add(new ExpectedEvent(MigratedCaseFileReceived.class, receivedFixture));
        assertEventsMatchExpected(actual, expected);
    }

    private static Stream<Arguments> xhibitAndLibra() {
        return Stream.of(
                Arguments.of(sourceSystem(SOURCE_SYSTEM_XHIBIT, SOURCE_SYSTEM_XHIBIT_IDENDIFIER), "json/aggregate/migrated-case-file-received-hearing-unscheduled.json", HEARING_DEFENDANT_VALIDATION_NOISE),
                Arguments.of(sourceSystem(SOURCE_SYSTEM_LIBRA, SOURCE_SYSTEM_LIBRA_IDENTIFIER), "json/aggregate/migrated-case-file-received-hearing-unscheduled-libra.json", HEARING_DEFENDANT_VALIDATION_NOISE_LIBRA));
    }

    @ParameterizedTest(name = "LIBRA initiation code {0}, custody status {1} -> rejected: {2}")
    @CsvSource(nullValues = "NULL", value = {"C, X, true", "C, NULL, true", "R, X, true", "C, U, false", "R, NULL, false", "Q, NULL, false"})
    void shouldRejectLibraCaseWithMissingOrInvalidCustodyStatus(final String initiationCode, final String custodyStatus, final boolean rejected) {
        final CaseFileInput input = libraCustodyStatusInput(initiationCode, custodyStatus);

        final List<Object> events = receiveMigratedCaseFile(input.receiveMigratedCaseFile(), input.prosecutionWithReferenceData());

        final List<MigratedCaseFileProcessed> failures = events.stream()
                .filter(MigratedCaseFileProcessed.class::isInstance)
                .map(MigratedCaseFileProcessed.class::cast)
                .filter(processed -> !processed.getProcessingIsSuccessful())
                .toList();
        assertThat(failures.stream().anyMatch(processed -> MISSING_OR_INVALID_CUSTODY_STATUS.equals(processed.getDescription())), is(rejected));
        assertThat(events.stream().anyMatch(MigratedCaseFileReceived.class::isInstance), is(!rejected));
        events.stream()
                .filter(MigratedCaseFileReceived.class::isInstance)
                .map(MigratedCaseFileReceived.class::cast)
                .forEach(received -> assertThat(received.getReceiveMigratedCaseFile().getMigratedCaseDetails().getDefendants().get(0).getIndividual().getCustodyStatus(), is(custodyStatus)));
    }

    // DD-43502 / DD-43888: offence inputs that must not reject the case. The XHIBIT rows pin that the new LIBRA
    // rejects (arrest date on a Charge case, committed date, end date, allocation decision date) do not leak into XHIBIT (AC-9).
    static Stream<Arguments> offenceProblemsNotRejected() {
        final SourceSystem xhibit = sourceSystem(SOURCE_SYSTEM_XHIBIT, SOURCE_SYSTEM_XHIBIT_IDENDIFIER);
        return Stream.of(
                Arguments.of("LIBRA future charge date", libraFutureChargeDateInput()),
                Arguments.of("LIBRA missing arrest date on a non-Charge (R) case", libraArrestDateInput("R", null)),
                Arguments.of("LIBRA not-guilty plea with no plea date", libraNotGuiltyMissingPleaDateInput()),
                Arguments.of("LIBRA unrecognised plea code", libraBadPleaCodeInput()),
                Arguments.of("XHIBIT missing arrest date on a Charge case", arrestDateInput(xhibit, "C", null)),
                Arguments.of("XHIBIT future arrest date on a Charge case", arrestDateInput(xhibit, "C", FUTURE_DATE)),
                Arguments.of("XHIBIT future committed date", futureCommittedDateInput(xhibit)),
                Arguments.of("XHIBIT date code 4 with no end date", missingEndDateInput(xhibit)),
                Arguments.of("LIBRA allocation decision with a past date", libraAllocationDecisionDateInput(PLEA_DATE_ANCHOR)),
                Arguments.of("XHIBIT allocation decision with no date", allocationDecisionDateInput(xhibit, null)));
    }

    @ParameterizedTest(name = "{0} — not rejected")
    @MethodSource("offenceProblemsNotRejected")
    void shouldNotRejectCaseForOffenceProblem(final String description, final CaseFileInput input) {
        final List<Object> actual = receiveMigratedCaseFile(input.receiveMigratedCaseFile(), input.prosecutionWithReferenceData());

        assertThat(actual.stream().anyMatch(MigratedCaseFileProcessed.class::isInstance), is(false));
    }

    // DD-43502 (AC-8): an unrecognised LIBRA plea code is an "Offence validation" warning, as XHIBIT.
    @Test
    void shouldRaiseOffenceValidationWarningForLibraUnrecognisedPleaCode() {
        final CaseFileInput input = libraBadPleaCodeInput();
        final List<Object> actual = receiveMigratedCaseFile(input.receiveMigratedCaseFile(), input.prosecutionWithReferenceData());

        assertThat(actual.stream()
                .filter(MigratedCaseValidatedWithWarnings.class::isInstance)
                .map(MigratedCaseValidatedWithWarnings.class::cast)
                .anyMatch(warning -> "Offence validation".equals(warning.getType()) && warning.getMessage().startsWith("INVALID_PLEA")), is(true));
    }

    private static final LocalDate FUTURE_DATE_OF_BIRTH = LocalDate.now(ZoneId.of("Europe/London")).plusYears(1);

    static Stream<Arguments> futureDefendantDateOfBirthInputs() {
        return Stream.of(
                Arguments.of("LIBRA", libraDateOfBirthInput(FUTURE_DATE_OF_BIRTH)),
                Arguments.of("XHIBIT", xhibitDateOfBirthInput(FUTURE_DATE_OF_BIRTH)));
    }

    // A future defendant date of birth is cleared and the case accepted, with the warning kept.
    @ParameterizedTest(name = "{0}")
    @MethodSource("futureDefendantDateOfBirthInputs")
    void shouldAcceptCaseAndClearFutureDefendantDateOfBirth(final String sourceSystemName, final CaseFileInput input) {
        final List<Object> actual = receiveMigratedCaseFile(input.receiveMigratedCaseFile(), input.prosecutionWithReferenceData());

        final ReceiveMigratedCaseFile accepted = acceptedCaseFile(actual);
        assertAll(
                () -> assertThat(actual.stream().anyMatch(MigratedCaseFileProcessed.class::isInstance), is(false)),
                () -> assertThat(accepted.getMigratedCaseDetails().getDefendants().get(0)
                        .getIndividual().getSelfDefinedInformation().getDateOfBirth(), nullValue()),
                () -> assertThat(actual.stream()
                        .filter(MigratedCaseValidatedWithWarnings.class::isInstance)
                        .map(MigratedCaseValidatedWithWarnings.class::cast)
                        .anyMatch(warning -> "Defendant validation".equals(warning.getType())
                                && warning.getMessage().equals("DEFENDANT_DOB_IN_FUTURE : [" + FUTURE_DATE_OF_BIRTH + "]")), is(true)));
    }

    private static ReceiveMigratedCaseFile acceptedCaseFile(final List<Object> events) {
        return Stream.concat(
                        events.stream()
                                .filter(MigratedCaseFileReceived.class::isInstance)
                                .map(MigratedCaseFileReceived.class::cast)
                                .map(MigratedCaseFileReceived::getReceiveMigratedCaseFile),
                        events.stream()
                                .filter(MigratedCaseValidatedCreationPending.class::isInstance)
                                .map(MigratedCaseValidatedCreationPending.class::cast)
                                .map(MigratedCaseValidatedCreationPending::getReceiveMigratedCaseFile))
                .findFirst()
                .orElseThrow();
    }

    @ParameterizedTest
    @MethodSource("uk.gov.moj.cpp.pcfdlrm.aggregate.AggregateScenarios#aggregateScenarios")
    void shouldEmitExpectedEventsForScenario(final AggregateScenario scenario) {
        final List<Object> actual = receiveMigratedCaseFile(scenario.input().receiveMigratedCaseFile(), scenario.input().prosecutionWithReferenceData());

        assertEventsMatchExpected(actual, scenario.expected());
    }

    /**
     * Collapses the 8-argument {@link CaseProcessingArgs} construction shared by every test above
     * except {@code shouldThrowNotYetImplementedWhenMaterialValidationFails}, which supplies its
     * own {@code documentMetadataReferenceDataList} and so builds its own.
     */
    private List<Object> receiveMigratedCaseFile(final ReceiveMigratedCaseFile command, final ProsecutionWithReferenceData data) {
        return migratedCaseFileAggregate.receiveMigratedCaseFile(new CaseProcessingArgs(
                command, data,
                List.of(caseRefDataEnricher), List.of(defendantRefDataEnricher),
                referenceDataQueryService, getSections(),
                getDocumentMetadataReferenceDataList(), List.of(migratedHearingRefDataEnricher))).toList();
    }

    private MigratedCaseDetails buildCaseDetailsWithHearing(final Integer courtRoomId) {
        final MigratedCaseDetails migCaseDetails = buildMigratedCaseDetails("MALE", "FEMALE", W.name(), W.name(), null, null, null, sourceSystem(SOURCE_SYSTEM_XHIBIT, SOURCE_SYSTEM_XHIBIT_IDENDIFIER));

        final MigratedDefendant defendant = migratedDefendant()
                .withValuesFrom(migCaseDetails.getDefendants().get(0))
                .withProsecutorDefendantId("DEF-001")
                .withOffences(List.of())
                .build();

        return MigratedCaseDetails.migratedCaseDetails()
                .withValuesFrom(migCaseDetails)
                .withDefendants(List.of(defendant))
                .withHearings(List.of(
                        MigratedHearing.migratedHearing()
                                .withCourtHearingLocation("C50EX00")
                                .withCourtRoomId(courtRoomId)
                                .withListedDefendants(List.of(
                                        ListedDefendant.listedDefendant()
                                                .withProsecutorDefendantId("DEF-001")
                                                .withListedOffences(List.of())
                                                .build()))
                                .build()))
                .build();
    }

    /**
     * Shared by {@link #shouldEmitExpectedEventsForScenario} and the standalone hearing-time
     * tests above — the latter can't join the {@code aggregateScenarios()} row harness because
     * each stubs {@code referenceDataQueryService} with scenario-specific courtroom/hearing-type
     * data (no per-row stubbing hook in the shared harness), but they still owe the same
     * whole-payload proof, not a single-field getter dig.
     */
    private static void assertEventsMatchExpected(final List<Object> actual, final List<ExpectedEvent> expected) {
        // Count first: an extra or missing event fails here, naming the problem, rather than
        // surfacing as a confusing payload diff at position 0.
        assertThat(actual, hasSize(expected.size()));

        final ObjectToJsonObjectConverter objectToJsonObjectConverter = new ObjectToJsonObjectConverter(new ObjectMapperProducer().objectMapper());
        for (int i = 0; i < actual.size(); i++) {
            final ExpectedEvent expectedEvent = expected.get(i);
            assertThat("event " + i, actual.get(i), instanceOf(expectedEvent.type()));
            assertThat("event " + i + " payload", objectToJsonObjectConverter.convert(actual.get(i)).toString(),
                    matchesWholePayload(expectedEvent.expectedJson(), expectedEvent.exclusions()));
        }
    }

    private static Map<String, ImmutablePair<String, String>> getSections() {
        return Map.of(
                "1", ImmutablePair.of("IDPC", "IDPC Bundle"),
                "2", ImmutablePair.of("MCEB", "Magistrates' court evidence bundle"),
                "3", ImmutablePair.of("WS", "Witness Statements"),
                "6", ImmutablePair.of("UM", "Unused material"),
                "8", ImmutablePair.of("WS", "Witness Statements"),
                "9", ImmutablePair.of("EX", "Exhibits"),
                "99", ImmutablePair.of("PSJH", "Private section - Judges & HMCTS")
        );

    }

    /**
     * Fixed ID, not {@code randomUUID()} — a {@code MaterialAdded} event carries whichever entry
     * matched, so a random ID here made every fixture built on it non-deterministic. Every material
     * in this test class uses {@code fileType "99"}, which {@link #getSections()} maps to
     * {@code ("PSJH", "Private section - Judges & HMCTS")} — {@code CCDocumentTypeValidationRule}
     * matches on the {@code section} string, so this is the only entry any test can ever resolve to.
     */
    private static List<DocumentTypeAccessReferenceData> getDocumentMetadataReferenceDataList() {
        return List.of(
                new DocumentTypeAccessReferenceData(false, null, "Defendant level",
                        UUID.fromString("d2d2d2d2-2222-4222-8222-222222222222"), "Private section - Judges & HMCTS", "PSJH", null, null, null));
    }
}
