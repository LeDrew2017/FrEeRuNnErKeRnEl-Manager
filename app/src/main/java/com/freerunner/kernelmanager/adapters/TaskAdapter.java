package com.freerunner.kernelmanager.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.databinding.ListItemTaskBinding;
import com.freerunner.kernelmanager.models.TaskItem;

import java.util.List;
import java.util.Locale;

public class TaskAdapter extends RecyclerView.Adapter<TaskAdapter.TaskViewHolder> {

    private final List<TaskItem> mTaskList;
    private final OnKillListener mListener;

    public interface OnKillListener {
        void onKillProcess(String pid, String name);
    }

    public TaskAdapter(List<TaskItem> taskList, OnKillListener listener) {
        this.mTaskList = taskList;
        this.mListener = listener;
    }

    @NonNull
    @Override
    public TaskViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        ListItemTaskBinding binding = ListItemTaskBinding.inflate(inflater, parent, false);
        return new TaskViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull TaskViewHolder holder, int position) {
        TaskItem taskItem = mTaskList.get(position);
        holder.bind(taskItem, mListener);
    }

    @Override
    public int getItemCount() {
        return mTaskList.size();
    }

    public void updateTasks(List<TaskItem> newTasks) {
        mTaskList.clear();
        mTaskList.addAll(newTasks);
        notifyDataSetChanged();
    }

    static class TaskViewHolder extends RecyclerView.ViewHolder {
        private final ListItemTaskBinding binding;

        public TaskViewHolder(ListItemTaskBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(TaskItem task, OnKillListener listener) {
            binding.textProcessName.setText(task.getName());
            Context context = binding.getRoot().getContext();
            binding.textProcessDetails.setText(context.getString(
                    R.string.task_manager_details_format,
                    task.getPid(),
                    task.getCpu(),
                    task.getMem()
            ));

            binding.buttonKillProcess.setOnClickListener(v ->
                    listener.onKillProcess(task.getPid(), task.getName())
            );
        }
    }
}
