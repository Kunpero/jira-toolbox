package org.example.jiratoolbox.cli;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CliArgumentParserTest {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Test
    void parsesReviewWithLongFlags() {
        CliArguments args = CliArgumentParser.parse(new String[]{
                "--type", "review",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03"
        }, DATE_FORMATTER);

        assertThat(args.type()).isEqualTo(ExecutionType.REVIEW);
        assertThat(args.startDate()).isEqualTo(LocalDate.of(2025, 10, 1));
        assertThat(args.toDate()).isEqualTo(LocalDate.of(2026, 3, 3));
        assertThat(args.excludeLabels()).isNull();
    }

    @Test
    void parsesKanbanWithShortFlagsAndExcludeLabels() {
        CliArguments args = CliArgumentParser.parse(new String[]{
                "-t", "kanban",
                "-s", "2025-10-01",
                "-e", "2026-03-03",
                "-x", "(labels not in (new_developer,outlier) or labels is empty)"
        }, DATE_FORMATTER);

        assertThat(args.type()).isEqualTo(ExecutionType.KANBAN);
        assertThat(args.startDate()).isEqualTo(LocalDate.of(2025, 10, 1));
        assertThat(args.toDate()).isEqualTo(LocalDate.of(2026, 3, 3));
        assertThat(args.excludeLabels()).isEqualTo("(labels not in (new_developer,outlier) or labels is empty)");
    }

    @Test
    void trimsWhitespaceAroundTypeAndDates() {
        CliArguments args = CliArgumentParser.parse(new String[]{
                "--type", " review ",
                "--startDate", " 2025-10-01 ",
                "--toDate", "\t2026-03-03\n"
        }, DATE_FORMATTER);

        assertThat(args.type()).isEqualTo(ExecutionType.REVIEW);
        assertThat(args.startDate()).isEqualTo(LocalDate.of(2025, 10, 1));
        assertThat(args.toDate()).isEqualTo(LocalDate.of(2026, 3, 3));
    }

    @Test
    void acceptsCaseInsensitiveType() {
        CliArguments args = CliArgumentParser.parse(new String[]{
                "--type", " ReViEw ",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03"
        }, DATE_FORMATTER);

        assertThat(args.type()).isEqualTo(ExecutionType.REVIEW);
    }

    @Test
    void rejectsUnsupportedType() {
        assertThatThrownBy(() -> CliArgumentParser.parse(new String[]{
                "--type", "metrics",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03"
        }, DATE_FORMATTER))
                .isInstanceOf(CliParsingException.class)
                .hasMessageContaining("Unsupported --type: metrics");
    }

    @Test
    void rejectsUnsupportedTypeWhenValueIsEmptyAfterTrim() {
        assertThatThrownBy(() -> CliArgumentParser.parse(new String[]{
                "--type", "   ",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03"
        }, DATE_FORMATTER))
                .isInstanceOf(CliParsingException.class)
                .hasMessageContaining("Unsupported --type:");
    }

    @Test
    void rejectsArgumentWithoutValue() {
        assertThatThrownBy(() -> CliArgumentParser.parse(new String[]{
                "--type", "review",
                "--startDate", "2025-10-01",
                "--toDate"
        }, DATE_FORMATTER))
                .isInstanceOf(CliParsingException.class)
                .hasMessageContaining("Missing value for argument: --toDate");
    }

    @Test
    void rejectsMissingValueWhenLastFlagIsShortToDateAlias() {
        assertThatThrownBy(() -> CliArgumentParser.parse(new String[]{
                "-t", "review",
                "-s", "2025-10-01",
                "-e"
        }, DATE_FORMATTER))
                .isInstanceOf(CliParsingException.class)
                .hasMessageContaining("Missing value for argument: -e");
    }

    @Test
    void rejectsMissingValueWhenExcludeLabelsIsLastFlag() {
        assertThatThrownBy(() -> CliArgumentParser.parse(new String[]{
                "--type", "kanban",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03",
                "--excludeLabels"
        }, DATE_FORMATTER))
                .isInstanceOf(CliParsingException.class)
                .hasMessageContaining("Missing value for argument: --excludeLabels");
    }

    @Test
    void rejectsDuplicateCanonicalFlag() {
        assertThatThrownBy(() -> CliArgumentParser.parse(new String[]{
                "--type", "review",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03",
                "-t", "review"
        }, DATE_FORMATTER))
                .isInstanceOf(CliParsingException.class)
                .hasMessageContaining("Duplicate argument: --type");
    }

    @Test
    void rejectsExcludeLabelsForReviewWhenValueIsBlankAfterTrim() {
        assertThatThrownBy(() -> CliArgumentParser.parse(new String[]{
                "--type", "review",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03",
                "--excludeLabels", "   "
        }, DATE_FORMATTER))
                .isInstanceOf(CliParsingException.class)
                .hasMessageContaining("--excludeLabels is only supported for kanban");
    }

    @Test
    void rejectsUnknownFlag() {
        assertThatThrownBy(() -> CliArgumentParser.parse(new String[]{
                "--type", "review",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03",
                "--bogus", "value"
        }, DATE_FORMATTER))
                .isInstanceOf(CliParsingException.class)
                .hasMessageContaining("Unknown argument: --bogus");
    }

    @Test
    void rejectsMissingRequiredToDate() {
        assertThatThrownBy(() -> CliArgumentParser.parse(new String[]{
                "--type", "review",
                "--startDate", "2025-10-01"
        }, DATE_FORMATTER))
                .isInstanceOf(CliParsingException.class)
                .hasMessageContaining("Missing required argument: --toDate");
    }

    @Test
    void rejectsInvalidDateFormat() {
        assertThatThrownBy(() -> CliArgumentParser.parse(new String[]{
                "--type", "review",
                "--startDate", "10/01/2025",
                "--toDate", "2026-03-03"
        }, DATE_FORMATTER))
                .isInstanceOf(CliParsingException.class)
                .hasMessageContaining("Invalid date for --startDate");
    }

    @Test
    void rejectsInvertedDateRange() {
        assertThatThrownBy(() -> CliArgumentParser.parse(new String[]{
                "--type", "review",
                "--startDate", "2026-03-03",
                "--toDate", "2025-10-01"
        }, DATE_FORMATTER))
                .isInstanceOf(CliParsingException.class)
                .hasMessageContaining("--startDate must be on or before --toDate")
                .hasMessageContaining("got 2026-03-03 .. 2025-10-01");
    }

    @Test
    void rejectsExcludeLabelsForReview() {
        assertThatThrownBy(() -> CliArgumentParser.parse(new String[]{
                "--type", "review",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03",
                "--excludeLabels", "labels is empty"
        }, DATE_FORMATTER))
                .isInstanceOf(CliParsingException.class)
                .hasMessageContaining("--excludeLabels is only supported for kanban");
    }

    @Test
    void parsesUsersFileWithLongFlag() {
        CliArguments args = CliArgumentParser.parse(new String[]{
                "--type", "review",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03",
                "--usersFile", "config/usersBNPL.md"
        }, DATE_FORMATTER);

        assertThat(args.usersFile()).isEqualTo(Path.of("config/usersBNPL.md"));
    }

    @Test
    void parsesUsersFileWithShortFlag() {
        CliArguments args = CliArgumentParser.parse(new String[]{
                "-t", "review",
                "-s", "2025-10-01",
                "-e", "2026-03-03",
                "-u", "/abs/team.md"
        }, DATE_FORMATTER);

        assertThat(args.usersFile()).isEqualTo(Path.of("/abs/team.md"));
    }

    @Test
    void usersFileIsNullWhenFlagOmitted() {
        CliArguments args = CliArgumentParser.parse(new String[]{
                "--type", "review",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03"
        }, DATE_FORMATTER);

        assertThat(args.usersFile()).isNull();
    }

    @Test
    void rejectsUsersFileForKanban() {
        assertThatThrownBy(() -> CliArgumentParser.parse(new String[]{
                "--type", "kanban",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03",
                "--usersFile", "config/usersBNPL.md"
        }, DATE_FORMATTER))
                .isInstanceOf(CliParsingException.class)
                .hasMessageContaining("--usersFile is only supported for review");
    }

    @Test
    void rejectsUsersFileForKanbanWhenValueIsBlankAfterTrim() {
        assertThatThrownBy(() -> CliArgumentParser.parse(new String[]{
                "--type", "kanban",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03",
                "--usersFile", "   "
        }, DATE_FORMATTER))
                .isInstanceOf(CliParsingException.class)
                .hasMessageContaining("--usersFile is only supported for review");
    }

    @Test
    void rejectsUsersFileWithInvalidPath() {
        assertThatThrownBy(() -> CliArgumentParser.parse(new String[]{
                "--type", "review",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03",
                "--usersFile", "bad path"
        }, DATE_FORMATTER))
                .isInstanceOf(CliParsingException.class)
                .hasMessageContaining("Invalid path for --usersFile")
                .hasMessageContaining("bad");
    }
}
