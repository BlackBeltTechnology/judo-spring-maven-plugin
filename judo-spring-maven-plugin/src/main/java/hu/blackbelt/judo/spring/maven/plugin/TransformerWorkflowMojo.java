package hu.blackbelt.judo.spring.maven.plugin;

/*-
 * #%L
 * JUDO Tatami JSL parent
 * %%
 * Copyright (C) 2018 - 2022 BlackBelt Technology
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

import hu.blackbelt.judo.generator.commons.ModelGenerator;
import hu.blackbelt.judo.generator.commons.TemplateHelperFinder;
import hu.blackbelt.judo.meta.jsl.jsldsl.ModelDeclaration;
import hu.blackbelt.judo.meta.jsl.jsldsl.ModelImportDeclaration;
import hu.blackbelt.judo.meta.jsl.jsldsl.runtime.JslDslModel;
import hu.blackbelt.judo.meta.jsl.runtime.JslParseException;
import hu.blackbelt.judo.meta.jsl.runtime.JslParser;
import hu.blackbelt.judo.meta.jsl.runtime.JslStreamSource;
import hu.blackbelt.judo.meta.psm.PsmUtils;
import hu.blackbelt.judo.meta.psm.generator.engine.PsmGenerator;
import hu.blackbelt.judo.meta.psm.generator.engine.PsmGeneratorParameter;
import hu.blackbelt.judo.meta.psm.runtime.PsmModel;
import hu.blackbelt.judo.tatami.jsl.workflow.DefaultWorkflow;
import hu.blackbelt.judo.tatami.jsl.workflow.DefaultWorkflowSave;
import hu.blackbelt.judo.tatami.jsl.workflow.DefaultWorkflowSetupParameters;
import hu.blackbelt.judo.tatami.jsl.workflow.WorkflowHelper;
import lombok.SneakyThrows;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.DependencyResolutionRequiredException;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugin.descriptor.PluginDescriptor;
import org.apache.maven.plugins.annotations.*;
import org.apache.maven.project.MavenProject;
import org.apache.maven.project.MavenProjectHelper;
import org.codehaus.plexus.classworlds.realm.ClassRealm;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.aether.repository.RemoteRepository;
import org.eclipse.xtext.diagnostics.Severity;
import org.eclipse.xtext.resource.XtextResource;
import org.eclipse.xtext.resource.XtextResourceSet;
import org.eclipse.xtext.util.CancelIndicator;
import org.eclipse.xtext.validation.CheckMode;
import org.eclipse.xtext.validation.IResourceValidator;
import org.eclipse.xtext.validation.Issue;
import org.jgrapht.Graph;
import org.jgrapht.graph.DefaultEdge;
import org.jgrapht.graph.SimpleGraph;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Mojo(name = "transformerWorkflow",
        requiresProject = true,
        defaultPhase = LifecyclePhase.GENERATE_SOURCES,
        requiresDependencyResolution = ResolutionScope.RUNTIME)
public class TransformerWorkflowMojo extends AbstractMojo {

    @Parameter(defaultValue = "${project}", readonly = true, required = true)
    public MavenProject project;

    @Component
    public RepositorySystem repoSystem;

    @Component
    protected MavenProjectHelper projectHelper;

    @Parameter(defaultValue = "${repositorySystemSession}", readonly = true, required = true)
    public RepositorySystemSession repoSession;

    @Parameter(defaultValue = "${project.remoteProjectRepositories}", readonly = true, required = true)
    public List<RemoteRepository> repositories;

    @Parameter(defaultValue = "${plugin}", readonly = true)
    public PluginDescriptor pluginDescriptor;

    @Parameter(property = "sources", defaultValue = "${project.basedir}/src/main/resources/model")
    public List<String> sources;

    @Parameter(property = "modelNames")
    public List<String> modelNames;

    @Parameter(property = "scanDependencies", defaultValue = "true")
    public Boolean scanDependencies = false;

    @Parameter(property = "sdkOutputDirectory")
    private File sdkOutputDirectory = null;

    @Parameter(property = "sdkPackagePrefix", defaultValue = "${project.groupId}")
    private String sdkPackagePrefix = null;

    @Parameter(property = "generateOptionalTypes", defaultValue = "true")
    private Boolean generateOptionalTypes = true;

    @Parameter(property = "ignorePsm2Asm", defaultValue = "false")
    public Boolean ignorePsm2Asm = false;

    @Parameter(property = "ignorePsm2AsmTrace", defaultValue = "true")
    public Boolean ignorePsm2AsmTrace = true;

    @Parameter(property = "ignorePsm2Measure", defaultValue = "false")
    public Boolean ignorePsm2Measure = false;

    @Parameter(property = "ignorePsm2MeasureTrace", defaultValue = "true")
    public Boolean ignorePsm2MeasureTrace = true;

    @Parameter(property = "ignoreAsm2Rdbms", defaultValue = "false")
    public Boolean ignoreAsm2Rdbms = false;

    @Parameter(property = "ignoreAsm2RdbmsTrace", defaultValue = "false")
    public Boolean ignoreAsm2RdbmsTrace = false;

    @Parameter(property = "ignoreRdbms2Liquibase", defaultValue = "false")
    public Boolean ignoreRdbms2Liquibase = false;

    @Parameter(property = "ignoreAsm2Expression", defaultValue = "false")
    public Boolean ignoreAsm2Expression = false;

    @Parameter(property = "destination", defaultValue = "${project.basedir}/target/generated-sources/model")
    public File destination;

    @Parameter(property = "modelVersion", defaultValue = "${project.version}")
    public String modelVersion;

    @Parameter(property = "srcModelTarget", defaultValue = "${project.basedir}/target/classes/model")
    public File srcModelTarget;

    @Parameter(property = "liquibaseFile", defaultValue = "${project.basedir}/target/classes/db/changelog/db.changelog-master.yaml")
    public File liquibaseFile;

    @Parameter(property = "dialects", defaultValue = "")
    public List<String> dialects;

    @Parameter(property = "runInParallel", defaultValue = "true")
    public Boolean runInParallel = true;

    @Parameter(property = "enableMetrics", defaultValue = "true")
    public Boolean enableMetrics = true;

    @Parameter(property = "ignoreJsl2Psm", defaultValue = "false")
    public Boolean ignoreJsl2Psm = false;

    @Parameter(property = "ignoreJsl2PsmTrace", defaultValue = "true")
    public Boolean ignoreJsl2PsmTrace = true;

    @Parameter(property = "validateModels", defaultValue = "false")
    public Boolean validateModels = false;

    @Parameter(property = "saveModels", defaultValue = "true")
    public Boolean saveModels = true;

    @Parameter(property = "sdkTemplateHelpers")
    private List<String> sdkTemplateHelpers = new ArrayList<>();


    @Parameter(property="sdkTemplateParameters", required = false, readonly = true)
    private HashMap<String, String> sdkTemplateParameters;

    @Parameter(property="sdkTemplateContextAccessor", required = false, readonly = true)
    private String sdkTemplateContextAccessor;

    @Parameter(property = "sdkTemplateCartridges", defaultValue =
            "mvn:hu.blackbelt.judo.generator:judo-psm-generator-sdk-core-common," +
            "mvn:hu.blackbelt.judo.generator:judo-psm-generator-sdk-core-api," +
            "mvn:hu.blackbelt.judo.generator:judo-psm-generator-sdk-core-impl," +
            "mvn:hu.blackbelt.judo.generator:judo-psm-generator-sdk-core-spring")

    private List<String> sdkTemplateCartridges = new ArrayList<>();

    @Parameter(property = "sdkTemplateActors")
    private List<String> sdkTemplateActors;

    Set<URL> classPathUrls = new HashSet<>();

    public TransformerWorkflowMojo() {
    }

    private void setContextClassLoader() throws DependencyResolutionRequiredException, MalformedURLException {
        // Project dependencies
        for (Object mavenCompilePath : project.getCompileClasspathElements()) {
            String currentPathProcessed = (String) mavenCompilePath;
            classPathUrls.add(new File(currentPathProcessed).toURI().toURL());
        }

        // Add plugin defined dependencies
        for (Artifact artifact : pluginDescriptor.getArtifacts()) {
            classPathUrls.add(getArtifactFile(artifact));
        }

        // Plugin dependencies
        final ClassRealm classRealm = pluginDescriptor.getClassRealm();
        classPathUrls.addAll(Arrays.asList(classRealm.getURLs()));

        URL[] urlsForClassLoader = classPathUrls.toArray(new URL[0]);
        getLog().debug("Set urls for URLClassLoader: " + Arrays.asList(urlsForClassLoader));

        // need to define parent classloader which knows all dependencies of the plugin
        ClassLoader classLoader = new URLClassLoader(urlsForClassLoader, TransformerWorkflowMojo.class.getClassLoader());
        Thread.currentThread().setContextClassLoader(classLoader);
    }

    @SneakyThrows({MalformedURLException.class})
    private URL getArtifactFile(Artifact artifact) {
        return artifact.getFile().toURI().toURL();
    }


    @Override
    public void execute() throws MojoExecutionException, MojoFailureException {

        ArtifactResolver artifactResolver = ArtifactResolver.builder()
                .log(getLog())
                .project(project)
                .repoSession(repoSession)
                .repositories(repositories)
                .repoSystem(repoSystem)
                .build();

        // Needed for to access project's dependencies.
        // Info: http://blog.chalda.cz/2018/02/17/Maven-plugin-and-fight-with-classloading.html
        try {
            setContextClassLoader();
        } catch (Exception e) {
            throw new MojoExecutionException("Failed to set classloader", e);
        }

        List<File> jslFiles = resolveJslFiles(artifactResolver);
        if (jslFiles.isEmpty()) {
            getLog().warn("No JSL files presented to process");
        }

        XtextResourceSet resourceSet = JslParser.loadJslFromFile(jslFiles);
        Collection<ModelDeclaration> allModelDeclcarations = JslParser.getAllModelDeclarationFromXtextResourceSet(resourceSet);

        Collection<String> effectiveModelsNames = calculateEffectiveModelDeclarations(allModelDeclcarations);
        Collection<ModelDeclaration> effectiveModels = allModelDeclcarations.stream().filter(m -> effectiveModelsNames.contains(m.getName())).collect(Collectors.toList());

        checkErrors(effectiveModels);

        for (ModelDeclaration modelDeclaration : effectiveModels) {
            String modelName = modelDeclaration.getName();
            JslDslModel jslDslModel = JslParser.getModelFromStreamSources(
                    modelName,
                    JslParser.collectReferencedModelDeclarations(modelDeclaration, allModelDeclcarations).stream().map(d -> d.eResource().getURI())
                            .map(s -> new File(s.toString()).toURI())
                            .map(s -> {
                                try {
                                    return new JslStreamSource(s.toURL().openStream(), org.eclipse.emf.common.util.URI.createURI("platform:/" + s.getPath()));
                                } catch (IOException e) {
                                    throw new RuntimeException("Could not open stream: " + s);
                                }
                            })
                            .collect(Collectors.toList()));

            DefaultWorkflow defaultWorkflow;
            File sdkOutputDirectory = calculateSdkOutput(modelName);

            Set<String> dialectsSet = calculateDialects(artifactResolver);
            generateLiquibaseFile(modelName, dialectsSet);

            DefaultWorkflowSetupParameters.DefaultWorkflowSetupParametersBuilder parameters =
                    DefaultWorkflowSetupParameters
                            .defaultWorkflowSetupParameters()
                            .modelVersion(modelVersion)
                            .runInParallel(runInParallel)
                            .enableMetrics(enableMetrics)
                            .ignoreJsl2Psm(ignoreJsl2Psm)
                            .ignorePsm2Asm(ignorePsm2Asm)
                            .ignorePsm2Measure(ignorePsm2Measure)
                            .ignoreAsm2Rdbms(ignoreAsm2Rdbms)
                            .ignoreAsm2sdk(true)
                            .ignoreAsm2Expression(ignoreAsm2Expression)
                            .ignoreRdbms2Liquibase(ignoreRdbms2Liquibase)
                            .ignorePsm2AsmTrace(ignorePsm2AsmTrace)
                            .ignoreAsm2RdbmsTrace(ignoreAsm2RdbmsTrace)
                            .ignorePsm2MeasureTrace(ignorePsm2MeasureTrace)
                            .ignoreJsl2PsmTrace(ignoreJsl2PsmTrace)
                            .validateModels(validateModels)
                            .modelName(modelName)
                            .dialectList(dialectsSet.stream().collect(Collectors.toList()));

            defaultWorkflow = new DefaultWorkflow(parameters);

            WorkflowHelper workflowHelper = new WorkflowHelper(defaultWorkflow);

            workflowHelper.loadJslModel(modelName, jslDslModel, null);

            Exception error = null;
            try {
                defaultWorkflow.startDefaultWorkflow();
            } catch (IllegalStateException e) {
                error = e;
            }

            if (destination != null && (error != null || saveModels)) {
                destination.mkdirs();
                try {
                    DefaultWorkflowSave.saveModels(defaultWorkflow.getTransformationContext(), destination, dialectsSet.stream().collect(Collectors.toList()));
                } catch (Exception e) {
                    if (error != null) {
                        throw new MojoFailureException("An error occurred during the execution phase of the workflow.", error);
                    }
                    throw new MojoFailureException("An error occurred during the saving phase of the workflow.", e);
                }
            }
            if (error != null) {
                throw new MojoFailureException("An error occurred during the execution phase of the workflow.", error);
            }

            PsmModel psmModel = defaultWorkflow.getTransformationContext().getByClass(PsmModel.class)
                    .orElseThrow(() -> new IllegalArgumentException("PSM Model does not found in transformation context"));

            try {
                generateSdk(psmModel, artifactResolver, sdkOutputDirectory);
            } catch (IOException | PsmModel.PsmValidationException e) {
                throw new MojoFailureException("An error occurred during the execution phase of the sdk code generation.", e);
            }

            project.addCompileSourceRoot(sdkOutputDirectory.getAbsolutePath());
            projectHelper.addResource(project, destination.getParentFile().getAbsolutePath(), List.of("model/**"), null);
        }
    }

    private void checkErrors(Collection<ModelDeclaration> modulesToProcess) throws MojoExecutionException {
        final List<Issue> errors = new ArrayList<>();

        for (ModelDeclaration modelDeclaration : modulesToProcess) {
            XtextResource jslResource = (XtextResource) modelDeclaration.eResource();
            final IResourceValidator validator = jslResource.getResourceServiceProvider().getResourceValidator();
            errors.addAll(validator.validate(jslResource, CheckMode.ALL, CancelIndicator.NullImpl)
                    .stream().filter(i -> i.getSeverity() == Severity.ERROR).collect(Collectors.toList()));
        }

        try {
            if (errors.size() > 0) {
                throw new JslParseException(errors);
            }
        } catch (JslParseException e) {
            throw new MojoExecutionException("Model errors", e);
        }
    }

    private File calculateSdkOutput(String modelName) {
        File sdkOutputDirectory = this.sdkOutputDirectory;
        if (destination != null && this.sdkOutputDirectory == null) {
            sdkOutputDirectory = new File(new File(destination, "sdk"), modelName.replaceAll("::", "_"));
            sdkOutputDirectory.mkdirs();
        }
        return sdkOutputDirectory;
    }

    private Set<String> calculateDialects(ArtifactResolver artifactResolver) throws MojoExecutionException {
        Set<String> dialectsSet = new HashSet<>();
        if (hasHsqldbDependency(artifactResolver)) {
            dialectsSet.add("hsqldb");
        }
        if (hasPostgresqlDependency(artifactResolver)) {
            dialectsSet.add("postgresql");
        }
        return dialectsSet;
    }

    private void generateLiquibaseFile(String modelName, Set<String> dialectsSet) throws MojoExecutionException {
        if (liquibaseFile != null) {
            String changeLogName = "";
            if (dialectsSet.size() == 1) {
                changeLogName = "classpath:model/" + modelName + "-liquibase_" + dialectsSet.stream().findAny().get() + ".changelog.xml";
            } else if (dialectsSet.contains("hsqldb")) {
                changeLogName = "classpath:model/" + modelName + "-liquibase_hsqldb.changelog.xml";
            }
            StringBuilder sb = new StringBuilder();
            sb.append(
                    "databaseChangeLog:\n" +
                            "  - include:\n" +
                            "      file: \"" + changeLogName + "\"");

            liquibaseFile.getParentFile().mkdirs();
            generateFile(sb.toString(), liquibaseFile);
        }
    }

    private List<File> resolveJslFiles(ArtifactResolver artifactResolver) throws MojoExecutionException {
        List<File> jslFiles = new ArrayList<>();

        for (String sourceUrl : getJslSourceFiles(artifactResolver)) {
            try {
                jslFiles.add(artifactResolver.getArtifact(sourceUrl));
            } catch (Exception e) {
                getLog().error("Could not add JSL file: " + sourceUrl);
            }
        }
        return jslFiles;
    }

    private Collection<String> getJslSourceFiles(ArtifactResolver artifactResolver) throws MojoExecutionException {
        Collection<String> sourceFiles = new ArrayList<>();

        Pattern searchPattern = Pattern.compile(".*\\.jsl$");
        if (scanDependencies) {
            sourceFiles.addAll(ResourceList.getResources(getLog(), classPathUrls, searchPattern )
                    .stream().filter(r -> !r.startsWith(srcModelTarget.getAbsolutePath()))
                    .collect(Collectors.toList()));
        }

        if (sources != null && sources.size() > 0) {
            for (String source : sources) {
                try {
                    URL artifactUrl = artifactResolver.getArtifact(source).toURI().toURL();
                    sourceFiles.addAll(ResourceList.getResources(getLog(), Set.of(artifactUrl), searchPattern));
                } catch (MalformedURLException ignored) {
                }
            }
        }
        return sourceFiles;
    }

    private Collection<String> calculateEffectiveModelDeclarations(Collection<ModelDeclaration> allModelDeclcarations) {
        List<String> effectiveModelNames = modelNames;

        if (modelNames == null || modelNames.size() == 0) {
            effectiveModelNames = getRootModelDeclarations(allModelDeclcarations)
                    .stream().map(m -> m.getName())
                    .collect(Collectors.toList());

            getLog().info("Model names have not been defined, possible candidates: "
                    + effectiveModelNames.stream().collect(Collectors.joining(", ")));
        }

        if (!project.getProperties().containsKey("judo-model-name")) {
            getLog().info("judo-model-name property is not defined, trying to calculate.");
            if (effectiveModelNames.size() == 1) {
                project.getProperties().put("judo-model-name", effectiveModelNames.get(0));
                getLog().info("judo-model-name property set to: " + effectiveModelNames.get(0));
            } else if (effectiveModelNames.size() > 1) {
                getLog().warn("Multiple model is defined as base model: " + effectiveModelNames.stream().collect(Collectors.joining(", "))
                        + "\nPlease select one and define in src/main/resources/application.yaml with judo.modelName property");
            }
        }
        return effectiveModelNames;
    }

    public void generateSdk(PsmModel psmModel, ArtifactResolver artifactResolver, File sdkOutputDirectory) throws MojoExecutionException, MojoFailureException, IOException, PsmModel.PsmValidationException {

        String packagePrefix = sdkPackagePrefix;
        if (packagePrefix == null) {
            packagePrefix = "";
        }
        else if (!packagePrefix.endsWith(".")) {
            packagePrefix = packagePrefix + ".";
        }

        HashMap effectiveTemplateParameters = new HashMap();
        effectiveTemplateParameters.put("generateOptionalTypes", "true");
        effectiveTemplateParameters.put("generatePayloadValidator", "true");
        effectiveTemplateParameters.put("apiPrefix", packagePrefix + "api");
        effectiveTemplateParameters.put("implPrefix", packagePrefix + "impl");
        effectiveTemplateParameters.put("springPrefix", packagePrefix + "spring");

        effectiveTemplateParameters.putAll(sdkTemplateParameters);

        try {
            LinkedHashMap<String, URI> uriMap = new LinkedHashMap<>();
            if (sdkTemplateCartridges != null) {
                for (String uri : sdkTemplateCartridges) {
                    uriMap.put(uri, artifactResolver.getResolvedTemplateDirectory(uri).toURI());
                }
            }

            Collection<Class> resolvedHelpers = new HashSet<>();
            for (String helperClass : sdkTemplateHelpers) {
                try {
                    Class clazz = Thread.currentThread().getContextClassLoader().loadClass(helperClass);
                    resolvedHelpers.add(clazz);
                } catch (Exception e) {
                    getLog().error("Could not load helper class: " + helperClass);
                }
            }

            AtomicReference<Class> contextAccessorClass = new AtomicReference<>();

            if (scanDependencies) {
                getLog().debug("Scanning classpath for helpers...");
                try {
                    Collection<Class> scannedHelpers = TemplateHelperFinder.collectHelpersAsClass(Thread.currentThread().getContextClassLoader());
                    for (Class helper : scannedHelpers) {
                        getLog().debug("Helper found: " + helper.getName());
                    }
                    if (scannedHelpers.size() == 0) {
                        getLog().warn("No class with @TemplateHelper found");
                    }
                    resolvedHelpers.addAll(scannedHelpers);
                } catch (IOException e) {
                    throw new MojoExecutionException("Could not scan dependencies", e);
                }

                if (sdkTemplateContextAccessor == null || sdkTemplateContextAccessor.isBlank()) {
                    TemplateHelperFinder.findContextAccessorAsClass(Thread.currentThread().getContextClassLoader()).ifPresent(c -> {
                        getLog().debug("ContextAccessor class found: " + c.getName());
                        contextAccessorClass.set(c);
                    });
                }
            }

            if (sdkTemplateContextAccessor != null && !"".equals(sdkTemplateContextAccessor.trim())) {
                try {
                    contextAccessorClass.set(Thread.currentThread().getContextClassLoader().loadClass(sdkTemplateContextAccessor));
                } catch (Exception e) {
                    throw new IllegalArgumentException("Could not load contextAccessor class: " + sdkTemplateContextAccessor, e);
                }
            }

            Map<String, Object> extras = project.getProperties().entrySet().stream().collect(
                    Collectors.toMap(
                            e -> String.valueOf(e.getKey()),
                            e -> e.getValue(),
                            (prev, next) -> next, HashMap::new
                    ));

            extras.putAll(repoSession.getConfigProperties());
            extras.putAll(effectiveTemplateParameters);

            PsmGenerator.generateToDirectory(PsmGeneratorParameter.psmGeneratorParameter()
                    .psmModel(psmModel)
                    .generatorContext(ModelGenerator.createGeneratorContext(
                            ModelGenerator.CreateGeneratorContextArgument.builder()
                                    .descriptorName("psm-sdk-core")
                                    .uris(uriMap)
                                    .helpers(resolvedHelpers)
                                    .contextAccessor(contextAccessorClass.get())
                                    .build()))
                    .targetDirectoryResolver(() -> sdkOutputDirectory)
                    .extraContextVariables(() -> extras)
                    .actorTypeTargetDirectoryResolver(a -> sdkOutputDirectory)
                    .actorTypePredicate(a -> sdkTemplateActors == null || sdkTemplateActors.isEmpty() || sdkTemplateActors.contains(PsmUtils.namespaceToString(a.getNamespace()) + "::" + a.getName())));

        } catch (URISyntaxException e) {
            throw new MojoExecutionException("Invalid URL: ", e);
        } catch (IOException e) {
            throw new MojoExecutionException("IO Error: ", e);
        } catch (Exception e) {
            throw new MojoExecutionException("Unknown exception: ", e);
        }
    }

    boolean hasHsqldbDependency(ArtifactResolver artifactResolver) throws MojoExecutionException {
        return artifactResolver.resolveArtifactFromDependencies("org.hsqldb:hsqldb", project.getArtifacts()) != null;
    }

    boolean hasPostgresqlDependency(ArtifactResolver artifactResolver) throws MojoExecutionException {
        return artifactResolver.resolveArtifactFromDependencies("org.postgresql:postgresql", project.getArtifacts()) != null;
    }

    private Set<ModelDeclaration> getRootModelDeclarations(Collection<ModelDeclaration> modelDeclarations) {
        Graph<ModelDeclaration, DefaultEdge> modelGraph = createModelGraph(modelDeclarations);

        Set<ModelDeclaration> roots = new HashSet<>();

        modelGraph.vertexSet().stream()
                .filter(key -> modelGraph.incomingEdgesOf(key).size() == 0)
                .filter(key -> modelDeclarations.contains(key))
                .forEach(key -> roots.add(key));

        return roots;
    }

    private Graph<ModelDeclaration, DefaultEdge> createModelGraph(Collection<ModelDeclaration> modelDeclarations)
    {
        Graph<ModelDeclaration, DefaultEdge> g = new SimpleGraph<>(DefaultEdge.class);

        for (ModelDeclaration modelDeclaration : modelDeclarations) {
            g.addVertex(modelDeclaration);
        }
        for (ModelDeclaration modelDeclaration : modelDeclarations) {
            for (ModelImportDeclaration importDeclaration : modelDeclaration.getImports()) {
                g.addEdge(modelDeclaration, importDeclaration.getModel());
            }
        }
        return g;
    }

    private static void generateFile(String stringToWrite, File outputFile) throws MojoExecutionException {
        try {
            FileWriter writer = new FileWriter(outputFile);
            writer.append(stringToWrite);
            writer.flush();
            writer.close();
        } catch (Exception exp) {
            throw new MojoExecutionException("Could not save file: " + outputFile);
        }
    }
}
