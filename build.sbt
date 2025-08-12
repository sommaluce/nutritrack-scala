ThisBuild / version := "0.1.0-SNAPSHOT"

ThisBuild / scalaVersion := "3.3.4"

lazy val root = (project in file("."))
  .settings(
    name := "introtosclafx",
    libraryDependencies ++= {

      val osName = (System.getProperty("os.name"), System.getProperty("os.arch")) match {
        case (n, a) if n.startsWith("Mac") && a == "aarch64" => "mac-aarch64"
        case (n, a) if n.startsWith("Mac") && a == "x86_64"  => "mac"
        case (n, _) if n.startsWith("Linux")                => "linux"
        case (n, _) if n.startsWith("Windows")              => "win"
        case _ => throw new Exception("Unknown platform!")
      }

      Seq("base", "controls", "graphics")
        .map(m => "org.openjfx" % s"javafx-$m" % "21.0.4" classifier osName)
    },
    libraryDependencies += "org.scalafx" %% "scalafx" % "21.0.0-R32",

    fork := true,
    javaOptions ++= Seq(
      "--add-modules", "javafx.controls,javafx.graphics"
    )
  )
//enable for sbt-assembly
//assembly / assemblyMergeStrategy := {
//  case PathList("META-INF", xs @ _*) => MergeStrategy.discard // Discard all META-INF files
//  case PathList("reference.conf")    => MergeStrategy.concat  // Concatenate config files
//  case PathList(ps @ _*) if ps.last.endsWith(".class") => MergeStrategy.first // Take the first class file
//  case _ => MergeStrategy.first // Apply first strategy to any other file
//}
