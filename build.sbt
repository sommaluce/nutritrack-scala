ThisBuild / version := "0.2.0"
ThisBuild / scalaVersion := "3.3.4"

lazy val root = (project in file(".")).settings(
  name := "nutritrack",
  Compile / run / mainClass := Some("gui.NutriTrackApp"),
  libraryDependencies ++= {
    val platform = (sys.props("os.name"), sys.props("os.arch")) match {
      case (os, "aarch64") if os.startsWith("Mac") => "mac-aarch64"
      case (os, _) if os.startsWith("Mac") => "mac"
      case (os, "aarch64") if os.startsWith("Linux") => "linux-aarch64"
      case (os, _) if os.startsWith("Linux") => "linux"
      case (os, _) if os.startsWith("Windows") => "win"
      case (os, arch) => sys.error(s"Unsupported JavaFX platform: $os ($arch)")
    }
    Seq("base", "graphics", "controls").map(module =>
      "org.openjfx" % s"javafx-$module" % "21.0.4" classifier platform
    )
  },
  libraryDependencies ++= Seq(
    "org.scalafx" %% "scalafx" % "21.0.0-R32",
    "org.xerial" % "sqlite-jdbc" % "3.46.1.3",
    "org.slf4j" % "slf4j-nop" % "1.7.36",
    "org.scalameta" %% "munit" % "1.0.2" % Test
  ),
  scalacOptions ++= Seq("-deprecation", "-feature", "-unchecked"),
  fork := true
)
