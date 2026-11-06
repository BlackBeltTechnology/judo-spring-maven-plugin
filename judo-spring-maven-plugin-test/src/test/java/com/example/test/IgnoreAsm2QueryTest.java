package com.example.test;

/*-
 * #%L
 * JUDO Spring maven plugin test
 * %%
 * Copyright (C) 2018 - 2023 BlackBelt Technology
 * %%
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0.
 * 
 * This Source Code may also be made available under the following Secondary
 * Licenses when the conditions for such availability set forth in the Eclipse
 * Public License, v. 2.0 are satisfied: GNU General Public License, version 2
 * with the GNU Classpath Exception which is
 * available at https://www.gnu.org/software/classpath/license.html.
 * 
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 * #L%
 */

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-7: the {@code transformerWorkflow} goal runs twice in this module's build (see pom.xml). The default execution
 * ({@code ignoreAsm2Query} unset) must save {@code Test-query.model}, the execution with
 * {@code ignoreAsm2Query=true} must save the other models but no query model.
 */
class IgnoreAsm2QueryTest {

    private static final Path TARGET = Paths.get(System.getProperty("basedir", "."), "target");

    @Test
    void queryModelIsSavedWhenIgnoreAsm2QueryIsUnset() {
        final Path model = TARGET.resolve("generated-sources/model");
        assertTrue(Files.isRegularFile(model.resolve("Test-expression.model")), "expression model is saved");
        assertTrue(Files.isRegularFile(model.resolve("Test-query.model")), "query model is saved by default");
    }

    @Test
    void queryModelIsNotSavedWhenIgnoreAsm2QueryIsTrue() throws IOException {
        final Path model = TARGET.resolve("ignore-asm2query/model");
        assertTrue(Files.isRegularFile(model.resolve("NoQuery-asm.model")), "other models are saved");
        assertTrue(Files.isRegularFile(model.resolve("NoQuery-expression.model")), "expression model is saved");
        assertTrue(Files.notExists(model.resolve("NoQuery-query.model")), "query model is skipped");
        try (DirectoryStream<Path> queryFiles = Files.newDirectoryStream(model, "*-query.model")) {
            assertFalse(queryFiles.iterator().hasNext(), "no *-query.model file in the destination");
        }
    }
}
