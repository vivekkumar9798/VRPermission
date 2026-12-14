package io.github.vivekkumar9798.permission.lint

import com.android.tools.lint.client.api.IssueRegistry
import com.android.tools.lint.client.api.Vendor
import com.android.tools.lint.detector.api.CURRENT_API
import com.android.tools.lint.detector.api.Issue

class VRPermissionIssueRegistry : IssueRegistry() {
    override val issues: List<Issue> = listOf(MissingManifestPermissionDetector.ISSUE)

    override val api: Int = CURRENT_API

    // Lint API 14 is AGP 8.0, the oldest AGP the library supports.
    override val minApi: Int = 14

    override val vendor: Vendor = Vendor(
        vendorName = "VRPermission",
        identifier = "io.github.vivekkumar9798:VRPermission",
        feedbackUrl = "https://github.com/vivekkumar9798/VRPermission/issues",
    )
}
