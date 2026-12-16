"use client";

import { useParams, useRouter, useSearchParams } from "next/navigation";
import { useState, type ReactNode } from "react";
import {
  LuArrowRightLeft,
  LuBellRing,
  LuPencil,
  LuTicket,
  LuTicketPlus,
  LuTrash2,
  LuUserCheck,
  LuUserMinus,
  LuUserPlus,
} from "react-icons/lu";
import {
  Avatar,
  Badge,
  Button,
  Card,
  CardHeader,
  ConfirmDialog,
  ErrorState,
  ListSkeleton,
  PageHeader,
  TextareaField,
  useToast,
} from "@/components/ui";
import { useAuth } from "@/features/auth/AuthProvider";
import { useLocations } from "@/features/locations/hooks";
import {
  FollowUpModal,
  TransferModal,
  TrialModal,
} from "@/features/people/ActionModals";
import { useAddNote, useChangeStage, usePerson } from "@/features/people/hooks";
import {
  FOLLOW_UP_LABEL,
  FOLLOW_UP_TONE,
  GENDER_LABEL,
  PAYMENT_MODE_LABEL,
  SOURCE_LABEL,
  STAGE_LABEL,
  STAGE_TONE,
  TRIAL_TYPE_LABEL,
} from "@/features/people/labels";
import { MembershipBadge } from "@/features/people/MembershipBadge";
import { DeletePersonDialog } from "@/features/people/DeletePersonDialog";
import { PersonFormModal } from "@/features/people/PersonFormModal";
import { SellMembershipModal } from "@/features/sales/SellMembershipModal";
import {
  MembershipsCard,
  PaymentsCard,
} from "@/features/sales/PersonMoneyCards";
import { useLocationPricing } from "@/features/plans/hooks";
import { errorMessage, isApiError } from "@/lib/api/errors";
import type { PersonDetail, PersonStage } from "@/lib/api/types";
import {
  formatDate,
  formatDateTime,
  formatMoney,
  formatPhone,
  todayIso,
} from "@/lib/format";

type Dialog = "edit" | "trial" | "followUp" | "transfer" | "sell" | null;

export default function PersonDetailPage() {
  const { id } = useParams<{ id: string }>();
  const { data: person, isPending, isError, error, refetch } = usePerson(id);

  if (isPending) {
    return (
      <Card>
        <ListSkeleton rows={4} />
      </Card>
    );
  }
  if (isError) {
    const notFound = isApiError(error) && error.status === 404;
    return (
      <>
        <PageHeader
          title="Members"
          backHref="/members"
          backLabel="All members"
        />
        <Card>
          <ErrorState
            message={
              notFound
                ? "This person does not exist or is not at your location."
                : errorMessage(error)
            }
            onRetry={notFound ? undefined : () => void refetch()}
          />
        </Card>
      </>
    );
  }
  return <PersonView person={person} />;
}

function PersonView({ person }: { person: PersonDetail }) {
  const toast = useToast();
  const { can } = useAuth();
  const { data: locations = [] } = useLocations();
  const changeStage = useChangeStage(person.id);
  // The dashboard's Renew button links here with ?sell=1.
  const [dialog, setDialog] = useState<Dialog>(
    useSearchParams().get("sell") === "1" ? "sell" : null,
  );
  const router = useRouter();
  const [deleting, setDeleting] = useState(false);
  const canDelete = can("MEMBER_DELETE");
  const [stageTarget, setStageTarget] = useState<PersonStage | null>(null);

  const canEnquiry = can("MEMBER_UPDATE") || can("LEAD_MANAGE");
  const canUpdate = can("MEMBER_UPDATE");
  const canSell = can("MEMBERSHIP_SELL");
  const canSeePayments = can("PAYMENT_VIEW");
  const openLocations = locations.filter(
    (l) => l.active && l.id !== person.locationId,
  );
  const canTransfer = can("MEMBER_TRANSFER") && openLocations.length > 0;
  const { data: pricing } = useLocationPricing(
    person.locationId,
    can("PLAN_VIEW"),
  );

  const locationName = (lid: string) =>
    locations.find((l) => l.id === lid)?.name ?? "Another location";
  const enquiry = person.stage === "LEAD" || person.stage === "TRIAL";
  const today = todayIso();

  const confirmStage = async () => {
    if (!stageTarget) {
      return;
    }
    try {
      await changeStage.mutateAsync(stageTarget);
      toast.success(
        stageTarget === "MEMBER"
          ? `${person.fullName} is now a member`
          : stageTarget === "INACTIVE"
            ? "Marked inactive"
            : "Reactivated as a lead",
      );
      setStageTarget(null);
    } catch (e) {
      setStageTarget(null);
      toast.error(errorMessage(e));
    }
  };

  return (
    <>
      <PageHeader
        title={person.fullName}
        backHref="/members"
        backLabel="All members"
        description={
          <span className="flex flex-wrap items-center gap-x-3 gap-y-2">
            <Badge tone={STAGE_TONE[person.stage]}>
              {STAGE_LABEL[person.stage]}
            </Badge>
            {(person.stage === "MEMBER" || person.paidUntil) && (
              <MembershipBadge
                standing={person.standing}
                daysLeft={person.daysLeft}
              />
            )}
            {formatPhone(person.phone)} · {locationName(person.locationId)}
          </span>
        }
        actions={
          <>
            {canEnquiry && (
              <Button
                variant="secondary"
                icon={<LuPencil className="size-4" />}
                onClick={() => setDialog("edit")}
              >
                Edit
              </Button>
            )}
            <Avatar
              name={person.fullName}
              photoUrl={person.photoUrl}
              size="lg"
            />
          </>
        }
      />

      {(canEnquiry || canUpdate || canTransfer || canSell || canDelete) && (
        <div className="mb-6 flex flex-wrap items-center gap-3">
          {canSell &&
            (person.stage !== "MEMBER" || person.standing === "NONE") && (
              <Button
                icon={<LuTicketPlus className="size-4" />}
                onClick={() => setDialog("sell")}
              >
                Sell membership
              </Button>
            )}
          {enquiry && canEnquiry && (
            <>
              <Button
                icon={<LuTicket className="size-4" />}
                onClick={() => setDialog("trial")}
              >
                Record trial / day pass
              </Button>
              <Button
                variant="secondary"
                icon={<LuBellRing className="size-4" />}
                onClick={() => setDialog("followUp")}
              >
                Follow-up
              </Button>
            </>
          )}
          {person.stage !== "MEMBER" && canUpdate && (
            <Button
              variant={enquiry ? "secondary" : "primary"}
              icon={<LuUserCheck className="size-4" />}
              onClick={() => setStageTarget("MEMBER")}
            >
              {person.stage === "INACTIVE"
                ? "Reactivate as member"
                : "Mark as member"}
            </Button>
          )}
          {person.stage === "INACTIVE" && canUpdate && (
            <Button
              variant="secondary"
              icon={<LuUserPlus className="size-4" />}
              onClick={() => setStageTarget("LEAD")}
            >
              Reactivate as lead
            </Button>
          )}
          {canTransfer && (
            <Button
              variant="secondary"
              icon={<LuArrowRightLeft className="size-4" />}
              onClick={() => setDialog("transfer")}
            >
              Transfer
            </Button>
          )}
          {person.stage !== "INACTIVE" && canUpdate && (
            <Button
              variant="dangerSoft"
              icon={<LuUserMinus className="size-4" />}
              onClick={() => setStageTarget("INACTIVE")}
            >
              Mark inactive
            </Button>
          )}
          {canDelete && (
            <Button
              variant="ghost"
              className="text-danger hover:bg-danger/10"
              icon={<LuTrash2 className="size-4" />}
              onClick={() => setDeleting(true)}
            >
              Delete
            </Button>
          )}
        </div>
      )}

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="space-y-6 lg:col-span-2">
          <Card>
            <CardHeader title="Details" />
            <dl className="grid gap-5 text-sm sm:grid-cols-2">
              <Detail label="Phone" value={formatPhone(person.phone)} />
              <Detail label="Email" value={person.email ?? "None"} />
              <Detail
                label="Gender"
                value={
                  person.gender ? GENDER_LABEL[person.gender] : "Not specified"
                }
              />
              <Detail
                label="Date of birth"
                value={
                  person.dateOfBirth
                    ? formatDate(person.dateOfBirth)
                    : "Not specified"
                }
              />
              <Detail
                label="Location"
                value={locationName(person.locationId)}
              />
              <Detail
                label="Assigned trainer"
                value={person.trainerName ?? "None yet"}
              />
              <Detail
                label="Source"
                value={
                  person.source
                    ? `${SOURCE_LABEL[person.source]}${person.partnerName ? ` · ${person.partnerName}` : ""}`
                    : "Not specified"
                }
              />
              <Detail
                label="WhatsApp updates"
                value={person.whatsappConsent ? "OK to message" : "No consent"}
              />
              <Detail
                label="Emergency contact"
                value={
                  person.emergencyContactName || person.emergencyContactPhone
                    ? [
                        person.emergencyContactName,
                        person.emergencyContactPhone &&
                          formatPhone(person.emergencyContactPhone),
                      ]
                        .filter(Boolean)
                        .join(" · ")
                    : "None"
                }
              />
              <Detail
                label="Joined"
                value={
                  person.joinedOn ? formatDate(person.joinedOn) : "Not yet"
                }
              />
              <Detail
                label="Address"
                value={person.address ?? "None"}
                className="sm:col-span-2"
              />
              {person.notes && (
                <Detail
                  label="About"
                  value={person.notes}
                  className="sm:col-span-2"
                />
              )}
            </dl>
          </Card>

          {(person.stage === "MEMBER" ||
            person.stage === "INACTIVE" ||
            person.paidUntil !== undefined) && (
            <MembershipsCard person={person} onSell={() => setDialog("sell")} />
          )}

          <Card>
            <CardHeader
              title="Trials and day passes"
              description="Visits before joining."
            />
            {person.trials.length === 0 ? (
              <p className="text-sm text-muted">
                No visits yet.
                {enquiry
                  ? " Record a free trial or a paid day pass when they visit."
                  : ""}
              </p>
            ) : (
              <ul className="divide-y divide-line">
                {person.trials.map((t) => (
                  <li
                    key={t.id}
                    className="flex flex-wrap items-center justify-between gap-2 py-3 first:pt-0 last:pb-0"
                  >
                    <div className="min-w-0">
                      <p className="font-semibold">
                        {TRIAL_TYPE_LABEL[t.type]} · {formatDate(t.visitDate)}
                      </p>
                      <p className="text-xs text-muted">
                        {locationName(t.locationId)}
                        {t.recordedBy ? ` · recorded by ${t.recordedBy}` : ""}
                        {t.notes ? ` · ${t.notes}` : ""}
                      </p>
                    </div>
                    <span className="text-sm font-semibold">
                      {t.feePaise > 0
                        ? `${formatMoney(t.feePaise)}${t.paymentMode ? ` · ${PAYMENT_MODE_LABEL[t.paymentMode]}` : ""}`
                        : "Free"}
                    </span>
                  </li>
                ))}
              </ul>
            )}
          </Card>

          {canSeePayments && <PaymentsCard person={person} />}

          <NotesCard person={person} canAdd={canEnquiry} />
        </div>

        <div className="space-y-6">
          {enquiry && (
            <Card>
              <CardHeader title="Follow-up" />
              <div className="space-y-2 text-sm">
                {person.followUpStatus && (
                  <Badge tone={FOLLOW_UP_TONE[person.followUpStatus]}>
                    {FOLLOW_UP_LABEL[person.followUpStatus]}
                  </Badge>
                )}
                <p
                  className={
                    person.followUpDate && person.followUpDate <= today
                      ? "font-semibold text-warning"
                      : "text-muted"
                  }
                >
                  {person.followUpDate
                    ? person.followUpDate === today
                      ? "Due today"
                      : `${person.followUpDate < today ? "Was due" : "Due"} ${formatDate(person.followUpDate)}`
                    : "No follow-up date set"}
                </p>
              </div>
            </Card>
          )}
          <Card>
            <CardHeader title="Location history" />
            {person.transfers.length === 0 ? (
              <p className="text-sm text-muted">
                Always at {locationName(person.locationId)}.
              </p>
            ) : (
              <ul className="space-y-3 text-sm">
                {person.transfers.map((t) => (
                  <li key={t.id}>
                    <p className="font-semibold">
                      {t.fromLocationName} → {t.toLocationName}
                    </p>
                    <p className="text-xs text-muted">
                      {formatDateTime(t.transferredAt)}
                      {t.transferredBy ? ` · ${t.transferredBy}` : ""}
                      {t.reason ? ` · ${t.reason}` : ""}
                    </p>
                  </li>
                ))}
              </ul>
            )}
          </Card>
          <p className="px-1 text-xs text-muted">
            Added {formatDateTime(person.createdAt)}
          </p>
        </div>
      </div>

      <PersonFormModal
        open={dialog === "edit"}
        onClose={() => setDialog(null)}
        person={person}
      />
      <DeletePersonDialog
        person={deleting ? person : null}
        onClose={() => setDeleting(false)}
        onDeleted={() => router.replace("/members")}
      />
      <SellMembershipModal
        open={dialog === "sell"}
        onClose={() => setDialog(null)}
        person={person}
      />
      <TrialModal
        open={dialog === "trial"}
        onClose={() => setDialog(null)}
        person={person}
        dayPassFeePaise={pricing?.dayPassFeePaise}
      />
      <FollowUpModal
        open={dialog === "followUp"}
        onClose={() => setDialog(null)}
        person={person}
      />
      <TransferModal
        open={dialog === "transfer"}
        onClose={() => setDialog(null)}
        person={person}
      />

      <ConfirmDialog
        open={stageTarget !== null}
        onClose={() => setStageTarget(null)}
        onConfirm={() => void confirmStage()}
        loading={changeStage.isPending}
        tone={stageTarget === "INACTIVE" ? "danger" : "primary"}
        confirmLabel={
          stageTarget === "MEMBER"
            ? "Mark as member"
            : stageTarget === "INACTIVE"
              ? "Mark inactive"
              : "Reactivate"
        }
        title={
          stageTarget === "MEMBER"
            ? `Make ${person.fullName} a member?`
            : stageTarget === "INACTIVE"
              ? `Mark ${person.fullName} inactive?`
              : `Reactivate ${person.fullName} as a lead?`
        }
      >
        {stageTarget === "MEMBER"
          ? "They move out of the follow-up list. Memberships and payments are added in the next step of the CRM."
          : stageTarget === "INACTIVE"
            ? "They stay on record with their history but leave the active lists. You can reactivate them any time."
            : "They go back to the follow-up list."}
      </ConfirmDialog>
    </>
  );
}

function NotesCard({
  person,
  canAdd,
}: {
  person: PersonDetail;
  canAdd: boolean;
}) {
  const toast = useToast();
  const add = useAddNote(person.id);
  const [body, setBody] = useState("");

  const submit = async () => {
    const text = body.trim();
    if (!text) {
      return;
    }
    try {
      await add.mutateAsync(text);
      setBody("");
      toast.success("Note added");
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };

  return (
    <Card>
      <CardHeader
        title="Notes"
        description="Calls, conversations and anything the team should know."
      />
      {canAdd && (
        <div className="mb-5 space-y-3">
          <TextareaField
            label="Add a note"
            rows={2}
            value={body}
            maxLength={2000}
            onChange={(e) => setBody(e.target.value)}
          />
          <Button
            size="sm"
            onClick={() => void submit()}
            loading={add.isPending}
            disabled={body.trim() === ""}
          >
            Add note
          </Button>
        </div>
      )}
      {person.noteEntries.length === 0 ? (
        <p className="text-sm text-muted">No notes yet.</p>
      ) : (
        <ul className="space-y-4">
          {person.noteEntries.map((n) => (
            <li
              key={n.id}
              className="rounded-xl border border-line p-3.5 text-sm"
            >
              <p className="whitespace-pre-wrap">{n.body}</p>
              <p className="mt-2 text-xs text-muted">
                {n.createdBy ? `${n.createdBy} · ` : ""}
                {formatDateTime(n.createdAt)}
              </p>
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}

function Detail({
  label,
  value,
  className,
}: {
  label: string;
  value: ReactNode;
  className?: string;
}) {
  return (
    <div className={className}>
      <dt className="text-xs font-semibold tracking-wider text-muted uppercase">
        {label}
      </dt>
      <dd className="mt-1.5 font-medium break-words">{value}</dd>
    </div>
  );
}
