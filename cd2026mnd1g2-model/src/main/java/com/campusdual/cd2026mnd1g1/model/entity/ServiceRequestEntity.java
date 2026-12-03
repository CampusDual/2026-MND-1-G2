package com.campusdual.cd2026mnd1g1.model.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "service_requests")
public class ServiceRequestEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long serviceRequestId;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "cabin_id", nullable = false)
    private CabinEntity cabin;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "stay_id")
    private CabinStayEntity cabinStay;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "category_id", nullable = false)
    private RequestCategoryEntity category;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "subcategory_id", nullable = false)
    private RequestSubcategoryEntity subcategory;
    private Integer quantity;
    @Column(length = 255)
    private String description;
    @Column(name = "delivered_quantity")
    private Integer deliveredQuantity;
    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;
    @Column(name = "cancelled_by", length = 80)
    private String cancelledBy;
    @Column(name = "priority", nullable = false)
    private String priority = "NORMAL";
    @Column(name = "automatic_priority", nullable = false)
    private String automaticPriority = "NORMAL";
    @Column(name = "priority_manually_changed", nullable = false)
    private Boolean priorityManuallyChanged = false;
    @Column(name = "attempt_count", nullable = false)
    private Integer attemptCount = 0;
    @Column(name = "cannot_complete_reason", length = 255)
    private String cannotCompleteReason;
    @Column(name = "cannot_complete_comment", length = 255)
    private String cannotCompleteComment;
    private String preferredDelivery;
    @Column(nullable = false) private String status;
    @Column(nullable = false) private LocalDateTime createdAt;
    @Column(nullable = false) private LocalDateTime updatedAt;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "worker_id", nullable = true)
    private WorkerEntity worker;
    @OneToMany(mappedBy = "serviceRequest", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<RequestStatusHistoryEntity> statusHistory = new ArrayList<>();
    public Long getServiceRequestId() { return serviceRequestId; }
    public CabinEntity getCabin() { return cabin; }
    public void setCabin(CabinEntity cabin) { this.cabin = cabin; }
    public CabinStayEntity getCabinStay() { return cabinStay; }
    public void setCabinStay(CabinStayEntity cabinStay) { this.cabinStay = cabinStay; }
    public RequestCategoryEntity getCategory() { return category; }
    public void setCategory(RequestCategoryEntity category) { this.category = category; }
    public RequestSubcategoryEntity getSubcategory() { return subcategory; }
    public void setSubcategory(RequestSubcategoryEntity subcategory) { this.subcategory = subcategory; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getDeliveredQuantity() { return deliveredQuantity; }
    public void setDeliveredQuantity(Integer deliveredQuantity) { this.deliveredQuantity = deliveredQuantity; }
    public LocalDateTime getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(LocalDateTime cancelledAt) { this.cancelledAt = cancelledAt; }
    public String getCancelledBy() { return cancelledBy; }
    public void setCancelledBy(String cancelledBy) { this.cancelledBy = cancelledBy; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getAutomaticPriority() { return automaticPriority; }
    public void setAutomaticPriority(String automaticPriority) { this.automaticPriority = automaticPriority; }
    public Boolean getPriorityManuallyChanged() { return priorityManuallyChanged; }
    public void setPriorityManuallyChanged(Boolean priorityManuallyChanged) { this.priorityManuallyChanged = priorityManuallyChanged; }
    public Integer getAttemptCount() { return attemptCount; }
    public void setAttemptCount(Integer attemptCount) { this.attemptCount = attemptCount; }
    public String getCannotCompleteReason() { return cannotCompleteReason; }
    public void setCannotCompleteReason(String cannotCompleteReason) { this.cannotCompleteReason = cannotCompleteReason; }
    public String getCannotCompleteComment() { return cannotCompleteComment; }
    public void setCannotCompleteComment(String cannotCompleteComment) { this.cannotCompleteComment = cannotCompleteComment; }
    public String getPreferredDelivery() { return preferredDelivery; }
    public void setPreferredDelivery(String preferredDelivery) { this.preferredDelivery = preferredDelivery; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public WorkerEntity getWorker() { return worker; }
    public void setWorker(WorkerEntity worker) { this.worker = worker; }
    public List<RequestStatusHistoryEntity> getStatusHistory() { return statusHistory; }
}
