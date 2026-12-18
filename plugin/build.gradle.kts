plugins {
	id("dev.arbjerg.lavalink.gradle-plugin") version "1.1.2"
}

base {
	archivesName = "zorlink-plugin"
}

lavalinkPlugin {
	name = "zorlink-plugin"
	path = "com.zorlink"
	apiVersion = "4.0.0"
	serverVersion = "4.0.5"
	configurePublishing = false
}

dependencies {
	implementation(project(":main"))
	implementation(project(":protocol"))
	implementation(project(":youtube-common"))
	implementation(project(":youtube-v2"))
	implementation("com.grack:nanojson:1.7")
	implementation("org.mozilla:rhino-engine:1.7.15")
	compileOnly("dev.arbjerg.lavalink:Lavalink-Server:4.0.5")
	compileOnly("dev.arbjerg:lavaplayer-ext-youtube-rotator:1.5.3")
	compileOnly("com.fasterxml.jackson.core:jackson-databind:2.17.0")
	compileOnly("org.jetbrains:annotations:24.0.1")
	compileOnly("org.slf4j:slf4j-api:2.0.7")
	compileOnly("ch.qos.logback:logback-classic:1.4.14")
	compileOnly("com.github.topi314.lavasearch:lavasearch:1.0.0")
	implementation("com.github.topi314.lavasearch:lavasearch-plugin-api:1.0.0")
	implementation("com.github.topi314.lavalyrics:lavalyrics-plugin-api:1.0.0")

	testImplementation(platform("org.junit:junit-bom:5.10.2"))
	testImplementation("org.junit.jupiter:junit-jupiter")
	testImplementation("org.mockito:mockito-core:5.12.0")
	testImplementation("org.springframework:spring-test:6.1.8")
}

tasks {
	jar {
		duplicatesStrategy = DuplicatesStrategy.EXCLUDE
		dependsOn(":main:jar", ":protocol:jar", ":protocol:jvmJar", ":youtube-common:jar", ":youtube-v2:jar")
		from(zipTree(project(":protocol").layout.buildDirectory.file("libs/zorlink-protocol-jvm-${project.version}.jar")))
	}
}

publishing {
	publications {
		create<MavenPublication>("maven") {
			from(components["java"])
			artifactId = base.archivesName.get()
		}
	}
}
