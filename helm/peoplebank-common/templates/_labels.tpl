{{/*
Labels shared by every PeopleBank object. Pass the root context (.).
Never use them in a selector: selectors cannot change after create, and
helm.sh/chart changes with every chart version.
*/}}
{{- define "peoplebank.commonLabels" -}}
app.kubernetes.io/instance: {{ .Release.Name }}
app.kubernetes.io/part-of: {{ .Values.global.partOf | default "peoplebank" }}
app.kubernetes.io/managed-by: {{ .Release.Service }}
helm.sh/chart: {{ printf "%s-%s" .Chart.Name .Chart.Version | replace "+" "_" | trunc 63 | trimSuffix "-" }}
{{- end -}}

{{/*
Labels for the metadata of one component's Deployment or Service.
Usage: {{ include "peoplebank.labels" (dict "ctx" $ "name" "redis") }}
*/}}
{{- define "peoplebank.labels" -}}
app: {{ .name }}
app.kubernetes.io/name: {{ .name }}
{{ include "peoplebank.commonLabels" .ctx }}
{{- end -}}

{{/*
Labels for a pod template. They leave out helm.sh/chart and managed-by, so a
new chart version alone does not restart every pod.
Usage: {{ include "peoplebank.podLabels" (dict "ctx" $ "name" "redis") }}
*/}}
{{- define "peoplebank.podLabels" -}}
app: {{ .name }}
app.kubernetes.io/name: {{ .name }}
app.kubernetes.io/instance: {{ .ctx.Release.Name }}
app.kubernetes.io/part-of: {{ .ctx.Values.global.partOf | default "peoplebank" }}
{{- end -}}
