/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
import io.github.piyushroshan.python.VenvTask
import java.net.HttpURLConnection
import java.net.URL
import org.gradle.internal.os.OperatingSystem

plugins {
  id("io.github.piyushroshan.python-gradle-miniforge-plugin") version "1.0.0"
}

pythonPlugin {
  pythonVersion.set(project.rootProject.extra["pythonVersion"].toString())
}

fun miniforgeOs(): String =
  when {
    OperatingSystem.current().isMacOsX -> "MacOSX"
    OperatingSystem.current().isWindows -> "Windows"
    else -> "Linux"
  }

fun shellQuote(value: String): String = "'${value.replace("'", "'\"'\"'")}'"

fun findExecutable(candidates: List<String>): String? {
  for (candidate in candidates) {
    try {
      val process = ProcessBuilder("sh", "-c", "command -v $candidate").redirectErrorStream(true).start()
      val resolved = process.inputStream.bufferedReader().use { it.readText().trim() }
      if (process.waitFor() == 0 && resolved.isNotEmpty()) {
        return resolved
      }
    } catch (_: Exception) {
      // Try the next executable candidate.
    }
  }

  return null
}

fun findSystemPython(): String {
  val candidates = listOf("python3", "python")
  val resolved = findExecutable(candidates)
  if (resolved != null) {
    return resolved
  }

  throw GradleException(
    "Unable to locate a system Python interpreter. Expected `python3` or `python` on PATH.",
  )
}

fun writeExecutableScript(file: File, content: String) {
  file.parentFile.mkdirs()
  file.writeText(content)
  file.setExecutable(true)
}

fun isVirtualEnvironmentVersionMatched(envDir: File, expectedVersion: String): Boolean {
  val pythonExecutable = envDir.resolve("bin/python")
  if (!pythonExecutable.exists()) {
    return false
  }

  return try {
    val process =
      ProcessBuilder(
        pythonExecutable.absolutePath,
        "-c",
        "import sys; print(f'{sys.version_info[0]}.{sys.version_info[1]}')",
      ).redirectErrorStream(true).start()
    val resolvedVersion = process.inputStream.bufferedReader().use { it.readText().trim() }
    process.waitFor() == 0 && resolvedVersion == expectedVersion
  } catch (_: Exception) {
    false
  }
}

fun isVirtualEnvironmentReady(envDir: File, expectedVersion: String): Boolean {
  if (!isVirtualEnvironmentVersionMatched(envDir, expectedVersion)) {
    return false
  }

  val pythonExecutable = envDir.resolve("bin/python")
  return try {
    val process =
      ProcessBuilder(
        pythonExecutable.absolutePath,
        "-m",
        "pip",
        "--version",
      ).redirectErrorStream(true).start()
    process.inputStream.bufferedReader().use { it.readText() }
    process.waitFor() == 0
  } catch (_: Exception) {
    false
  }
}

fun bootstrapLocalPythonEnvironment() {
  if (OperatingSystem.current().isWindows) {
    return
  }

  val miniforgeDir = project.rootDir.resolve(".gradle/python/${miniforgeOs()}/Miniforge3")
  val requestedPythonVersion = project.rootProject.extra["pythonVersion"].toString()
  val envName = "python-$requestedPythonVersion"
  val envDir = miniforgeDir.resolve("envs/$envName")
  val uvExecutable = findExecutable(listOf("uv"))
  val systemPython = findSystemPython()
  val condaExec = miniforgeDir.resolve("condabin/conda")
  val createEnvCommand =
    uvExecutable?.let {
      "${shellQuote(it)} venv --seed --python ${shellQuote(requestedPythonVersion)} \"${'$'}env_dir\""
    } ?: "${shellQuote(systemPython)} -m venv \"${'$'}env_dir\""

  miniforgeDir.resolve("condabin").mkdirs()
  miniforgeDir.resolve("bin").mkdirs()
  miniforgeDir.resolve("envs").mkdirs()

  if (envDir.exists() && !isVirtualEnvironmentReady(envDir, requestedPythonVersion)) {
    envDir.deleteRecursively()
  }

  writeExecutableScript(
    condaExec,
    """
    |#!/bin/sh
    |set -eu
    |
    |command_name="${'$'}{1:-}"
    |if [ "${'$'}command_name" != "create" ]; then
    |  echo "Unsupported conda shim command: ${'$'}command_name" >&2
    |  exit 1
    |fi
    |shift
    |
    |env_name=""
    |while [ "${'$'}#" -gt 0 ]; do
    |  case "${'$'}1" in
    |    --name)
    |      env_name="${'$'}2"
    |      shift 2
    |      ;;
    |    python=*)
    |      shift
    |      ;;
    |    *)
    |      shift
    |      ;;
    |  esac
    |done
    |
    |if [ -z "${'$'}env_name" ]; then
    |  echo "Missing environment name for conda create" >&2
    |  exit 1
    |fi
    |
    |env_dir=${shellQuote(miniforgeDir.resolve("envs").absolutePath)}/"${'$'}env_name"
    |if [ ! -d "${'$'}env_dir" ]; then
    |  $createEnvCommand
    |fi
    |""".trimMargin(),
  )

  writeExecutableScript(
    miniforgeDir.resolve("bin/activate"),
    """
    |#!/bin/sh
    |
    |_gravitino_conda_activate() {
    |  env_name="${'$'}1"
    |  env_dir=${shellQuote(miniforgeDir.resolve("envs").absolutePath)}/"${'$'}env_name"
    |  if [ ! -d "${'$'}env_dir" ]; then
    |    echo "Python environment ${'$'}env_name does not exist at ${'$'}env_dir." >&2
    |    return 1
    |  fi
    |
    |  export VIRTUAL_ENV="${'$'}env_dir"
    |  export PATH="${'$'}env_dir/bin:${'$'}PATH"
    |  return 0
    |}
    |
    |conda() {
    |  if [ "${'$'}#" -ge 2 ] && [ "${'$'}1" = "activate" ]; then
    |    _gravitino_conda_activate "${'$'}2"
    |    return ${'$'}?
    |  fi
    |
    |  ${shellQuote(condaExec.absolutePath)} "${'$'}@"
    |}
    |""".trimMargin(),
  )

  if (!envDir.exists()) {
    if (uvExecutable != null) {
      project.exec {
        commandLine(uvExecutable, "venv", "--seed", "--python", requestedPythonVersion, envDir.absolutePath)
      }
    } else {
      project.exec {
        commandLine(systemPython, "-m", "venv", envDir.absolutePath)
      }
    }
  }
}

fun deleteCacheDir(targetDir: String) {
  project.fileTree(project.projectDir).matching {
    include("**/$targetDir/**")
  }.forEach { file ->
    val targetDirPath = file.path.substring(0, file.path.lastIndexOf(targetDir) + targetDir.length)
    project.file(targetDirPath).deleteRecursively()
  }
}

var gravitinoServerProcess: Process? = null

fun startGravitinoServerInProcess() {
  val distributionDir = project.rootDir.resolve("distribution/package")
  val confDir = distributionDir.resolve("conf")
  val logDir = distributionDir.resolve("logs")
  val logFile = logDir.resolve("gravitino-server.out")
  logDir.mkdirs()

  val javaHome = System.getenv("JAVA_HOME") ?: System.getProperty("java.home")
  val javaRunner =
    if (javaHome.isNullOrBlank()) {
      "java"
    } else {
      project.file(javaHome).resolve("bin/java").absolutePath
    }

  val command = mutableListOf(
    javaRunner,
    "-Dfile.encoding=UTF-8",
    "-Dlog4j2.configurationFile=file://${confDir.absolutePath}/log4j2.properties",
    "-Dgravitino.log.path=${logDir.absolutePath}",
    "-Dgravitino.server.name=gravitino-server",
    "-Xms1024m",
    "-Xmx1024m",
    "-XX:MaxMetaspaceSize=512m",
    "-cp",
    "${distributionDir.resolve("libs").absolutePath}/*:${confDir.absolutePath}",
    "org.apache.gravitino.server.GravitinoServer",
  )

  val process =
    ProcessBuilder(command)
      .directory(distributionDir)
      .redirectOutput(ProcessBuilder.Redirect.appendTo(logFile))
      .redirectError(ProcessBuilder.Redirect.appendTo(logFile))
      .apply {
        environment()["GRAVITINO_HOME"] = distributionDir.absolutePath
        environment()["GRAVITINO_CONF_DIR"] = confDir.absolutePath
        environment()["GRAVITINO_LOG_DIR"] = logDir.absolutePath
      }
      .start()
  gravitinoServerProcess = process
}

fun stopGravitinoServerInProcess() {
  val process = gravitinoServerProcess ?: return
  if (process.isAlive) {
    process.destroy()
    if (!process.waitFor(10, java.util.concurrent.TimeUnit.SECONDS)) {
      process.destroyForcibly()
      process.waitFor(10, java.util.concurrent.TimeUnit.SECONDS)
    }
  }
  gravitinoServerProcess = null
}


fun waitForServerIsReady(host: String = "http://localhost", port: Int = 8090, timeout: Long = 180000) {
  val startTime = System.currentTimeMillis()
  var exception: java.lang.Exception?
  val urlString = "$host:$port/metrics"
  val successPattern = Regex("\"version\"\\s*:")

  println("Waiting for server to be ready at $urlString (timeout: ${timeout / 1000}s)...")
  while (true) {
    try {
      val url = URL(urlString)
      val connection = url.openConnection() as HttpURLConnection
      connection.requestMethod = "GET"
      connection.connectTimeout = 1000
      connection.readTimeout = 1000

      val responseCode = connection.responseCode
      if (responseCode == 200) {
        val response = connection.inputStream.bufferedReader().use { it.readText() }
        if (successPattern.containsMatchIn(response)) {
          val duration = System.currentTimeMillis() - startTime
          println("\nServer is ready! Took ${duration / 1000.0} seconds.")
          return  // If this succeeds, the API is up and running
        } else {
          exception = RuntimeException("API returned unexpected response: $response")
        }
      } else {
        exception = RuntimeException("Received non-200 response code: $responseCode")
      }
    } catch (e: Exception) {
      // API is not available yet, continue to wait
      exception = e
    }

    if (System.currentTimeMillis() - startTime > timeout) {
      throw RuntimeException("Timed out waiting for API to be available", exception)
    }

    // Print a dot to indicate waiting
    print(".")
    System.out.flush() // Ensure the dot is printed immediately
    Thread.sleep(500)  // Wait for 0.5 second before checking again
  }
}

fun gravitinoServer(operation: String) {
    if (operation == "start") {
      val process = ProcessBuilder("${project.rootDir.path}/distribution/package/bin/gravitino.sh", operation).start()
      val exitCode = process.waitFor()
      val currentContext = process.inputStream.bufferedReader().readText()
      println("Gravitino server status: $currentContext")
      if (exitCode != 0) {
        println("Gravitino server execution failed with exit code $exitCode, trying in-process startup.")
      }
      try {
        waitForServerIsReady()
      } catch (e: Exception) {
        println("Gravitino script startup is unavailable, trying in-process startup: ${e.message}")
        startGravitinoServerInProcess()
        waitForServerIsReady()
      }
      return
    }

    stopGravitinoServerInProcess()
    val process = ProcessBuilder("${project.rootDir.path}/distribution/package/bin/gravitino.sh", operation).start()
    val exitCode = process.waitFor()
    if (exitCode != 0) {
      println("Gravitino server execution failed with exit code $exitCode")
    }
}

fun generatePypiProjectHomePage() {
  try {
    val inputFile = file("${project.rootDir}/docs/how-to-use-python-client.md")
    val outputFile = file("README.md")

    // Copy the contents of the how-to-use-python-client.md file to the README.md file for PyPi
    // release, remove the front matter as PyPi doesn't support README file contains front
    // matter.
    val lines = inputFile.readLines()
    var skipFrontMatterHead = false
    var skipFrontMatterEnd = false
    for (line in lines) {
      if (line.trim() == "---") {
        if (!skipFrontMatterHead) {
          skipFrontMatterHead = true
          continue
        } else if (!skipFrontMatterEnd) {
          skipFrontMatterEnd = true
          continue
        }
      }
      if (skipFrontMatterHead && skipFrontMatterEnd) {
        outputFile.appendText(line + "\n")
      }
    }

    // Because the README.md file is generated from the how-to-use-python-client.md file, the
    // relative path of the images in the how-to-use-python-client.md file is incorrect. We need
    // to fix the relative path of the images/markdown to the absolute path.
    val content = outputFile.readText()
    val docsUrl = "https://gravitino.apache.org/docs/latest"

    // Use regular expression to match the `[](./a/b/c.md?language=python)` or `[](./a/b/c.md#arg1)` link in the content
    // Convert `[](./a/b/c.md?language=python)` to `[](https://gravitino.apache.org/docs/latest/a/b/c/language=python)`
    val patternDocs = Regex("""(?<!!)\[([^\]]+)]\(\.\/([^)]+)\.md([?#][^)]+)?\)""")
    val contentUpdateDocs = patternDocs.replace(content) { matchResult ->
      val text = matchResult.groupValues[1]
      val path = matchResult.groupValues[2]
      val params = matchResult.groupValues[3]
      "[$text]($docsUrl/$path/$params)"
    }

    // Use regular expression to match the `![](./a/b/c.png)` link in the content
    // Convert `![](./a/b/c.png)` to `[](https://github.com/apache/gravitino/blob/main/docs/a/b/c.png?raw=true)`
    val assertUrl = "https://github.com/apache/gravitino/blob/main/docs"
    val patternImage = """!\[([^\]]+)]\(\./assets/([^)]+)\)""".toRegex()
    val contentUpdateImage = patternImage.replace(contentUpdateDocs) { matchResult ->
      val altText = matchResult.groupValues[1]
      val fileName = matchResult.groupValues[2]
      "![${altText}]($assertUrl/assets/$fileName?raw=true)"
    }

    val readmeFile = file("README.md")
    readmeFile.writeText(contentUpdateImage)
  } catch (e: Exception) {
    throw GradleException("Failed to generate client-python/README.md.")
  }
}

tasks {
  val bootstrapPythonEnv by registering {
    doLast {
      bootstrapLocalPythonEnvironment()
    }
  }

  named("miniforgeSetup") {
    dependsOn(bootstrapPythonEnv)
  }

  val pipEnvironment = mapOf("PIP_INDEX_URL" to "https://pypi.org/simple")

  val pipInstall by registering(VenvTask::class) {
    venvExec = "sh"
    args =
      listOf(
        "-c",
        "python -m pip install -r requirements-test.txt && python -m pip install -e . --no-deps",
      )
    environment = pipEnvironment
  }

  val pipInstallIntegration by registering(VenvTask::class) {
    dependsOn(pipInstall)
    venvExec = "python"
    args = listOf("-m", "pip", "install", "llama-index==0.13.0")
    environment = pipEnvironment
  }

  val pipInstallDocs by registering(VenvTask::class) {
    dependsOn(pipInstall)
    venvExec = "python"
    args = listOf("-m", "pip", "install", "sphinx==7.1.2", "furo==2024.8.6")
    environment = pipEnvironment
  }

  val pipInstallDeploy by registering(VenvTask::class) {
    dependsOn(pipInstall)
    venvExec = "python"
    args = listOf("-m", "pip", "install", "twine==5.1.1")
    environment = pipEnvironment
  }

  val black by registering(VenvTask::class) {
    dependsOn(pipInstall)
    venvExec = "black"
    args = listOf("./gravitino", "./tests", "./scripts")
  }

  val pylint by registering(VenvTask::class) {
    dependsOn(pipInstall)
    mustRunAfter(black)
    venvExec = "pylint"
    args = listOf("./gravitino", "./tests", "./scripts")
  }

  register("integrationCoverageReport", VenvTask::class){
    venvExec = "coverage"
    args = listOf("html")
    workingDir = projectDir.resolve("./tests/integration")
  }

  val build by registering(VenvTask::class) {
    dependsOn(pylint)
    venvExec = "python"
    args = listOf("scripts/generate_version.py")
  }

  val integrationTest by registering(VenvTask::class) {
    dependsOn(pipInstallIntegration, ":compileDistribution")

    doFirst {
      gravitinoServer("start")
    }

    venvExec = "coverage"
    args = listOf("run", "--branch", "-m", "unittest")
    workingDir = projectDir.resolve("./tests/integration")
    val dockerTest = project.rootProject.extra["dockerTest"] as? Boolean ?: false
    val envMap = mapOf<String, Any>().toMutableMap()
    if (dockerTest) {
      envMap.putAll(mapOf(
        "PYTHON_BUILD_PATH" to project.rootDir.path + "/clients/client-python/build"
      ))
    }
    envMap.putAll(mapOf(
      "PROJECT_VERSION" to project.version,
      "GRAVITINO_HOME" to project.rootDir.path + "/distribution/package",
      "START_EXTERNAL_GRAVITINO" to "true",
      "DOCKER_TEST" to dockerTest.toString(),
      "GRAVITINO_CI_HIVE_DOCKER_IMAGE" to "apache/gravitino-ci:hive-0.1.13",
      "GRAVITINO_OAUTH2_SAMPLE_SERVER" to "datastrato/sample-authorization-server:0.3.0",
      // Set the PYTHONPATH to the client-python directory, make sure the tests can import the
      // modules from the client-python directory.
      "PYTHONPATH" to "${project.rootDir.path}/clients/client-python"
    ))
    environment = envMap

    doLast {
      gravitinoServer("stop")
    }
  }

  val unitCoverageReport by registering(VenvTask::class){
    venvExec = "coverage"
    args = listOf("html")
    workingDir = projectDir.resolve("./tests/unittests")
  }

  val unitTests by registering(VenvTask::class) {
    venvExec = "coverage"
    args = listOf("run", "--branch", "-m", "unittest")
    workingDir = projectDir.resolve("./tests/unittests")

    environment = mapOf(
      // Set the PYTHONPATH to the client-python directory, make sure the tests can import the
      // modules from the client-python directory.
      "PYTHONPATH" to "${project.rootDir.path}/clients/client-python"
    )

    finalizedBy(unitCoverageReport)
  }

  register("test", VenvTask::class) {
    val skipUTs = project.hasProperty("skipTests")
    val skipITs = project.hasProperty("skipITs")
    val skipAllTests = skipUTs && skipITs
    if (!skipAllTests) {
      dependsOn(pipInstall, pylint)
      if (!skipUTs) {
        dependsOn(unitTests)
      }
      if (!skipITs) {
        dependsOn(integrationTest)
      }
    }
  }

  register("doc", VenvTask::class) {
    dependsOn(pipInstallDocs)
    workingDir = projectDir.resolve("./docs")
    venvExec = "make"
    args = listOf("html")
  }

  val distribution by registering(VenvTask::class) {
    dependsOn(build)
    doFirst {
      delete("README.md")
      generatePypiProjectHomePage()
      delete("dist")
      copy {
        into("${project.rootDir}/clients/client-python")
        rename { fileName ->
          fileName.replace(".bin", "")
        }
      }
    }

    venvExec = "python"
    args = listOf("setup.py", "sdist")

    doLast {
      delete("README.md")
    }
  }

  // Deploy to https://pypi.org/project/gravitino/
  register("deploy", VenvTask::class) {
    dependsOn(distribution, pipInstallDeploy)
    val twine_password = System.getenv("TWINE_PASSWORD")
    venvExec = "twine"
    args = listOf("upload", "dist/*", "-p${twine_password}")
  }

  register("clean", Delete::class) {
    delete("build")
    delete("dist")
    delete("docs/build")
    delete("docs/source/generated")
    delete("gravitino/version.ini")
    delete("apache_gravitino.egg-info")
    delete("tests/unittests/htmlcov")
    delete("tests/unittests/.coverage")
    delete("tests/integration/htmlcov")
    delete("tests/integration/.coverage")

    doLast {
      deleteCacheDir(".pytest_cache")
      deleteCacheDir("__pycache__")
    }
  }

  matching {
    it.name.endsWith("envSetup")
  }.all {
    // add install package and code formatting before any tasks
    finalizedBy(pipInstall, black, pylint, build)
  }
}
