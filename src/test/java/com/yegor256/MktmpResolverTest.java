/*
 * SPDX-FileCopyrightText: Copyright (c) 2024-2026 Yegor Bugayenko
 * SPDX-License-Identifier: MIT
 */
package com.yegor256;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;

/**
 * Test case for {@link MktmpResolver}.
 *
 * @since 0.1.0
 */
@ExtendWith(MktmpResolver.class)
final class MktmpResolverTest {

    /**
     * Temporary static path field.
     */
    @Mktmp
    private static Path shared;

    /**
     * Temporary path field.
     */
    @Mktmp
    private Path field;

    /**
     * Temporary file field.
     */
    @Mktmp
    private File folder;

    @BeforeAll
    static void onceTemp(@Mktmp final Path tmp) {
        MatcherAssert.assertThat(
            "the directory is there, once for all tests",
            tmp.toFile().exists(),
            Matchers.is(true)
        );
        MatcherAssert.assertThat(
            "the directory name is proper",
            tmp.toString(),
            Matchers.allOf(
                Matchers.containsString("MktmpResolverTest"),
                Matchers.containsString("onceTemp"),
                Matchers.containsString("1st-")
            )
        );
    }

    @ParameterizedTest
    @CsvSource({
        "1, 1st", "2, 2nd", "3, 3rd", "4, 4th",
        "11, 11th", "12, 12th", "13, 13th",
        "21, 21st", "22, 22nd", "23, 23rd",
        "111, 111th", "112, 112th", "113, 113th"
    })
    void formatsOrdinalSuffix(final int num, final String expected) {
        MatcherAssert.assertThat(
            "ordinal suffix must follow English rules, teens always take 'th'",
            MktmpResolver.ordinal(num),
            Matchers.equalTo(expected)
        );
    }

    @Test
    void rejectsBlockedParent(@TempDir final Path tmp) throws Exception {
        final Path parent = Paths.get(
            "target", "mktmp", tmp.getFileName().toString(), "rejectsBlockedParent"
        ).toAbsolutePath();
        Files.createDirectories(parent.getParent());
        Files.write(parent, new byte[0]);
        try {
            final ExtensionContext ext = Mockito.mock(ExtensionContext.class);
            Mockito.when(ext.getTestClass()).thenReturn(Optional.empty());
            Mockito.when(ext.getDisplayName()).thenReturn(tmp.getFileName().toString());
            final ParameterContext param = Mockito.mock(ParameterContext.class);
            Mockito.when(param.getParameter()).thenReturn(
                MktmpResolverTest.class.getDeclaredMethod(
                    "rejectsBlockedParent", Path.class
                ).getParameters()[0]
            );
            Assertions.assertTimeoutPreemptively(
                Duration.ofSeconds(2L),
                () -> {
                    final IllegalStateException err = Assertions.assertThrows(
                        IllegalStateException.class,
                        () -> new MktmpResolver().resolveParameter(param, ext),
                        "a blocked parent must fail instead of retrying forever"
                    );
                    MatcherAssert.assertThat(
                        "the failure identifies the parent directory",
                        err.getMessage(),
                        Matchers.containsString(parent.toString())
                    );
                    MatcherAssert.assertThat(
                        "the filesystem error is preserved",
                        err.getCause(),
                        Matchers.instanceOf(IOException.class)
                    );
                }
            );
        } finally {
            Files.delete(parent);
        }
    }

    @Test
    void formatsOrdinalWithLatinDigitsInAnyLocale() {
        final Locale before = Locale.getDefault();
        Locale.setDefault(Locale.forLanguageTag("th-TH-u-nu-thai"));
        try {
            MatcherAssert.assertThat(
                "ordinal must use Latin digits whatever the default locale is",
                MktmpResolver.ordinal(12),
                Matchers.equalTo("12th")
            );
        } finally {
            Locale.setDefault(before);
        }
    }

    @Test
    void createsTempDir(@Mktmp final Path tmp) {
        MatcherAssert.assertThat(
            "the directory is there",
            tmp.toFile().exists(),
            Matchers.is(true)
        );
    }

    @Test
    void worksAlsoWithFile(@Mktmp final File tmp) {
        MatcherAssert.assertThat(
            "the directory is there too",
            tmp.exists(),
            Matchers.is(true)
        );
    }

    @Test
    void worksWithPathField() {
        MatcherAssert.assertThat(
            "the path field is injected",
            this.field.toFile().exists(),
            Matchers.is(true)
        );
    }

    @Test
    void worksWithFileField() {
        MatcherAssert.assertThat(
            "the file field is injected",
            this.folder.exists(),
            Matchers.is(true)
        );
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void createsProperDirName(@Mktmp final Path tmp) {
        MatcherAssert.assertThat(
            "the directory name is proper",
            tmp.toString(),
            Matchers.containsString(
                "target/mktmp/MktmpResolverTest/createsProperDirName/1st-"
            )
        );
    }

    @EnabledOnOs({OS.LINUX, OS.MAC})
    @ParameterizedTest
    @ValueSource(strings = {"first", "second"})
    void makesManyDirs(final String arg, @Mktmp final Path tmp) {
        MatcherAssert.assertThat(
            "the directory is properly named",
            tmp.toString(),
            Matchers.containsString("MktmpResolverTest/makesManyDirs/2nd-")
        );
    }

    @Test
    void createsTwoDirectories(@Mktmp final Path first, @Mktmp final Path second) {
        MatcherAssert.assertThat(
            "the directory is there",
            first.toString().equals(second.toString()),
            Matchers.is(false)
        );
    }

    @Test
    void doesntConflictWithJunit(@TempDir final Path first, @Mktmp final Path second) {
        MatcherAssert.assertThat(
            "both directories must exist",
            first.toFile().exists() && second.toFile().exists(),
            Matchers.is(true)
        );
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void makesAbsolutePath(@Mktmp final Path tmp) {
        MatcherAssert.assertThat(
            "the path is absolute",
            tmp.toString(),
            Matchers.startsWith("/")
        );
    }

    @Test
    void worksWithStaticField() {
        MatcherAssert.assertThat(
            "the static field is injected",
            MktmpResolverTest.shared.toFile().exists(),
            Matchers.is(true)
        );
    }

    @Test
    void rejectsFinalField() {
        final MktmpResolverTest.Sample sample = new MktmpResolverTest.Sample(
            Path.of("final")
        );
        MatcherAssert.assertThat(
            String.format("the error explains why %s cannot be injected", sample.temp),
            Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> new MktmpResolver().postProcessTestInstance(sample, null),
                "final field must be rejected with a clear error"
            ).getMessage(),
            Matchers.containsString("must not be final")
        );
    }

    @ParameterizedTest
    @CsvSource({
        "CON, ~CON", "PrN, ~PrN", "aux, ~aux", "nul.txt, ~nul.txt",
        "COM1, ~COM1", "com9, ~com9", "Lpt1, ~Lpt1", "LPT9, ~LPT9",
        "COM¹, ~COM¹", "LPT³.log, ~LPT³.log",
        "console, console", "auxiliary, auxiliary", "COM10, COM10", "LPT0, LPT0"
    })
    void usesSafeDisplayName(final String display, final String expected) throws Exception {
        final ExtensionContext ext = Mockito.mock(ExtensionContext.class);
        Mockito.when(ext.getTestClass()).thenReturn(Optional.empty());
        Mockito.when(ext.getDisplayName()).thenReturn(display);
        final ParameterContext param = Mockito.mock(ParameterContext.class);
        Mockito.when(param.getParameter()).thenReturn(
            MktmpResolverTest.class.getDeclaredMethod(
                "createsTempDir", Path.class
            ).getParameters()[0]
        );
        MatcherAssert.assertThat(
            "the display name must be safe without altering ordinary names",
            ((Path) new MktmpResolver().resolveParameter(param, ext))
                .getParent().getParent().getFileName().toString(),
            Matchers.equalTo(expected)
        );
    }

    /**
     * Fixture whose class, method and field names are reserved by Windows.
     *
     * @since 0.1.0
     */
    @Nested
    @ExtendWith(MktmpResolver.class)
    final class Con {

        /**
         * A path field with a reserved name.
         */
        @Mktmp
        private Path nul;

        @Test
        void aux(@Mktmp final Path tmp) {
            MatcherAssert.assertThat(
                "the reserved class, method and field names must be escaped",
                List.of(tmp.getParent(), this.nul.getParent()),
                Matchers.contains(
                    Paths.get("target", "mktmp", "~Con", "~aux").toAbsolutePath(),
                    Paths.get("target", "mktmp", "~Con", "~nul").toAbsolutePath()
                )
            );
        }
    }

    /**
     * Fixture with a final annotated field.
     *
     * @since 0.1.0
     */
    private static final class Sample {

        /**
         * Final field that cannot be injected.
         */
        @Mktmp
        private final Path temp;

        /**
         * New fixture.
         *
         * @param path Initial field value
         */
        Sample(final Path path) {
            this.temp = path;
        }
    }
}
