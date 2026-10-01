// Content is a consumer, not a store of content.
//
// The editorial surface — hero slides, campaign rails, banners, static pages —
// is authored in a headless CMS that marketing already runs. This module holds
// the contract the rest of the platform reads content through, and the adapter
// that fetches it. It deliberately owns no tables: content this platform stored
// would be content two systems could disagree about, and the one an editor can
// see is the one that wins.
dependencies {
    implementation(project(":shared"))
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
}
