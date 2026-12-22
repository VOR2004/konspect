package ru.itis.infrastructure.ydb;

import ru.itis.support.ClasspathResources;

/** Именованные YQL-запросы; параметры данных передаются отдельно через SDK. */
final class YdbQueries {
    static final String SAVE = ClasspathResources.requiredText("/queries/save.yql");
    static final String SNAPSHOT = ClasspathResources.requiredText("/queries/snapshot.yql");
    static final String FIND_JOB = ClasspathResources.requiredText("/queries/find_job.yql");
    static final String MARK_PUBLISHED = ClasspathResources.requiredText("/queries/mark_published.yql");
    static final String LIST_JOBS = ClasspathResources.requiredText("/queries/list_jobs.yql");
    static final String PENDING_EVENTS = ClasspathResources.requiredText("/queries/pending_events.yql");
    static final String READ_OWNER = ClasspathResources.requiredText("/queries/read_owner.yql");
    static final String CLAIM = ClasspathResources.requiredText("/queries/claim.yql");
    static final String ADVANCE = ClasspathResources.requiredText("/queries/advance.yql");
    static final String EXPIRE = ClasspathResources.requiredText("/queries/expire.yql");
    static final String RECOVER_DUE = ClasspathResources.requiredText("/queries/recover_due.yql");

    private YdbQueries() { }
}
